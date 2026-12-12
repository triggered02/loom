use crate::context::{build_context, compact_conversation};
use crate::models::{ChatMessage, MessageStep, ToolCall, ToolResult, UsageTokens};
use crate::providers::{LLMMessage, ProviderEvent, StreamOptions, ToolCallMsg};
use crate::skills::enabled_skills;
use crate::state::AppState;
use crate::store::summary_of;
use crate::tools::{execute_tool, label_for, tool_defs, ToolContext};
use crate::util::{new_id, now_iso};
use futures_util::stream::BoxStream;
use futures_util::StreamExt;
use serde_json::{Value, json};
use std::sync::{Arc, Mutex};

#[derive(Default)]
struct Partial {
    content: String,
    thinking: String,
    steps: Vec<MessageStep>,
    artifact_ids: Vec<String>,
    input_tokens: Option<u64>,
    output_tokens: Option<u64>,
}

struct PartialGuard {
    state: AppState,
    conversation_id: String,
    message_id: String,
    provider_id: String,
    model: String,
    partial: Arc<Mutex<Partial>>,
    armed: bool,
}

impl PartialGuard {
    fn push_text(&self, text: &str) {
        if let Ok(mut p) = self.partial.lock() {
            p.content.push_str(text);
        }
    }

    fn push_thinking(&self, text: &str) {
        if let Ok(mut p) = self.partial.lock() {
            p.thinking.push_str(text);
        }
    }

    fn push_step(&self, step: MessageStep) {
        if let Ok(mut p) = self.partial.lock() {
            p.steps.push(step);
        }
    }

    fn push_artifact(&self, id: &str) {
        if let Ok(mut p) = self.partial.lock() {
            p.artifact_ids.push(id.to_string());
        }
    }

    fn set_usage(&self, input: Option<u64>, output: Option<u64>) {
        if let Ok(mut p) = self.partial.lock() {
            if input.is_some() {
                p.input_tokens = input;
            }
            if output.is_some() {
                p.output_tokens = output;
            }
        }
    }

    fn disarm(&mut self) {
        self.armed = false;
    }
}

impl Drop for PartialGuard {
    fn drop(&mut self) {
        if !self.armed {
            return;
        }
        let Ok(partial) = self.partial.lock() else {
            return;
        };
        if partial.content.trim().is_empty() && partial.steps.is_empty() {
            return;
        }
        let message = ChatMessage {
            id: self.message_id.clone(),
            role: "assistant".into(),
            content: partial.content.clone(),
            attachments: None,
            thinking: if partial.thinking.is_empty() {
                None
            } else {
                Some(partial.thinking.clone())
            },
            tool_calls: None,
            tool_results: None,
            steps: if partial.steps.is_empty() {
                None
            } else {
                Some(partial.steps.clone())
            },
            usage: Some(UsageTokens {
                input_tokens: partial.input_tokens,
                output_tokens: partial.output_tokens,
            }),
            provider_id: Some(self.provider_id.clone()),
            model: Some(self.model.clone()),
            created_at: now_iso(),
            stopped: true,
            error: None,
            artifact_ids: if partial.artifact_ids.is_empty() {
                None
            } else {
                Some(partial.artifact_ids.clone())
            },
            context: None,
        };
        let store = self.state.store.clone();
        let conversation_id = self.conversation_id.clone();
        tokio::spawn(async move {
            store.add_message(&conversation_id, message).await;
        });
    }
}

pub fn run_agent(
    state: AppState,
    conversation_id: String,
    user_message: ChatMessage,
) -> BoxStream<'static, Value> {
    Box::pin(async_stream::stream! {
        let mut conversation = match state.store.get_conversation(&conversation_id).await {
            Some(c) => c,
            None => {
                yield json!({"type": "error", "message": "Conversation not found."});
                return;
            }
        };
        let settings = state.settings().await;
        let (adapter, _provider) = match state.adapter_for(&conversation.provider_id).await {
            Ok(v) => v,
            Err(err) => {
                yield json!({"type": "error", "message": err.message, "detail": err.detail});
                return;
            }
        };
        yield json!({
            "type": "start",
            "providerId": conversation.provider_id,
            "model": conversation.model,
            "userMessage": user_message,
        });

        let skills = enabled_skills(&state.store).await;
        let memories = state.store.memories().await;
        let project = if let Some(pid) = &conversation.project_id {
            state.store.projects().await.into_iter().find(|p| &p.id == pid)
        } else {
            None
        };

        let mut context = build_context(&conversation, &settings, &skills, &memories, project.as_ref());
        if settings.context_mode == "summarize"
            && conversation.messages.len() > 10
            && (context.estimated_tokens as f64) > (context.budget as f64 * 0.82)
        {
            yield json!({"type": "compacting"});
            if let Ok(Some(_)) = compact_conversation(&state.store, &adapter, &conversation, 6).await {
                if let Some(fresh) = state.store.get_conversation(&conversation_id).await {
                    conversation = fresh;
                    context = build_context(&conversation, &settings, &skills, &memories, project.as_ref());
                }
            }
        }
        let percent = if context.budget > 0 {
            ((context.estimated_tokens as f64 / context.budget as f64) * 100.0).min(100.0) as f32
        } else {
            0.0
        };
        yield json!({
            "type": "context",
            "estimatedTokens": context.estimated_tokens,
            "budget": context.budget,
            "percent": percent,
        });

        let mut tools = tool_defs();
        if skills.is_empty() {
            tools.retain(|t| t.name != "use_skill");
        }
        let mut working = context.messages.clone();
        let mut content = String::new();
        let mut thinking = String::new();
        let mut steps: Vec<MessageStep> = vec![];
        let mut tool_calls: Vec<ToolCall> = vec![];
        let mut tool_results: Vec<ToolResult> = vec![];
        let mut artifact_ids: Vec<String> = vec![];
        let mut input_tokens: Option<u64> = None;
        let mut output_tokens: Option<u64> = None;
        let mut guard = PartialGuard {
            state: state.clone(),
            conversation_id: conversation_id.clone(),
            message_id: new_id(),
            provider_id: conversation.provider_id.clone(),
            model: conversation.model.clone(),
            partial: Arc::new(Mutex::new(Partial::default())),
            armed: true,
        };

        for round in 0..6 {
            let opts = StreamOptions {
                model: conversation.model.clone(),
                messages: working.clone(),
                tools: tools.clone(),
                temperature: settings.temperature,
                max_tokens: settings.max_output_tokens,
            };
            let mut stream = adapter.stream(opts);
            let mut round_text = String::new();
            let mut calls: Vec<ToolCallMsg> = vec![];
            let mut failed: Option<(String, Option<String>)> = None;
            while let Some(event) = stream.next().await {
                match event {
                    Ok(ProviderEvent::Text(text)) => {
                        if round > 0
                            && !content.is_empty()
                            && !content.ends_with(char::is_whitespace)
                            && !text.starts_with(char::is_whitespace)
                        {
                            content.push_str("\n\n");
                            guard.push_text("\n\n");
                            yield json!({"type": "delta", "text": "\n\n"});
                        }
                        round_text.push_str(&text);
                        content.push_str(&text);
                        guard.push_text(&text);
                        yield json!({"type": "delta", "text": text});
                    }
                    Ok(ProviderEvent::Thinking(text)) => {
                        thinking.push_str(&text);
                        guard.push_thinking(&text);
                        yield json!({"type": "thinking_delta", "text": text});
                    }
                    Ok(ProviderEvent::ToolCall { id, name, args }) => {
                        calls.push(ToolCallMsg { id, name, args });
                    }
                    Ok(ProviderEvent::Usage { input, output }) => {
                        if input.is_some() {
                            input_tokens = input;
                        }
                        if output.is_some() {
                            output_tokens = output;
                        }
                        guard.set_usage(input_tokens, output_tokens);
                        yield json!({"type": "usage", "inputTokens": input_tokens, "outputTokens": output_tokens});
                    }
                    Err(err) => {
                        failed = Some((err.message, err.detail));
                        break;
                    }
                }
            }

            if let Some((message, detail)) = failed {
                let assistant = ChatMessage {
                    id: guard.message_id.clone(),
                    role: "assistant".into(),
                    content: content.clone(),
                    attachments: None,
                    thinking: if thinking.is_empty() { None } else { Some(thinking.clone()) },
                    tool_calls: None,
                    tool_results: None,
                    steps: if steps.is_empty() { None } else { Some(steps.clone()) },
                    usage: Some(UsageTokens { input_tokens, output_tokens }),
                    provider_id: Some(conversation.provider_id.clone()),
                    model: Some(conversation.model.clone()),
                    created_at: now_iso(),
                    stopped: true,
                    error: Some(message.clone()),
                    artifact_ids: None,
                    context: None,
                };
                state.store.add_message(&conversation_id, assistant).await;
                guard.disarm();
                yield json!({"type": "error", "message": message, "detail": detail});
                return;
            }

            if calls.is_empty() {
                break;
            }

            working.push(LLMMessage {
                role: "assistant".into(),
                content: round_text,
                images: vec![],
                tool_calls: calls.clone(),
                tool_call_id: None,
                tool_name: None,
            });

            for call in calls {
                let label = label_for(&call.name, &call.args);
                yield json!({
                    "type": "tool_start",
                    "id": call.id,
                    "name": call.name,
                    "label": label,
                });
                let ctx = ToolContext {
                    store: &state.store,
                    client: &state.client,
                    conversation_id: &conversation_id,
                };
                let outcome = execute_tool(&ctx, &call.name, &call.args).await;
                yield json!({
                    "type": "tool_end",
                    "id": call.id,
                    "name": call.name,
                    "ok": outcome.ok,
                    "summary": outcome.summary,
                    "detail": outcome.detail,
                });
                if let Some(skill) = &outcome.skill {
                    yield json!({
                        "type": "skill",
                        "name": skill.name,
                        "title": skill.title,
                        "description": skill.description,
                    });
                }
                if let Some(artifact) = &outcome.artifact {
                    artifact_ids.push(artifact.id.clone());
                    guard.push_artifact(&artifact.id);
                    yield json!({"type": "artifact", "artifact": artifact});
                }
                steps.push(outcome.step.clone());
                guard.push_step(outcome.step);
                tool_calls.push(ToolCall {
                    id: call.id.clone(),
                    name: call.name.clone(),
                    args: call.args.clone(),
                });
                tool_results.push(ToolResult {
                    id: call.id.clone(),
                    name: call.name.clone(),
                    ok: outcome.ok,
                    summary: outcome.summary.clone(),
                    detail: outcome.detail.clone(),
                });
                working.push(LLMMessage::tool_result(
                    &call.id,
                    &call.name,
                    outcome.llm_content,
                ));
            }

            if round == 5 {
                content.push_str("\n\n_I reached the tool-call limit for one turn. Ask me to continue if you need more._");
            }
        }

        if content.trim().is_empty() && steps.is_empty() {
            let message = "The provider returned an empty response.".to_string();
            let assistant = ChatMessage {
                id: guard.message_id.clone(),
                role: "assistant".into(),
                content: String::new(),
                attachments: None,
                thinking: None,
                tool_calls: None,
                tool_results: None,
                steps: None,
                usage: Some(UsageTokens { input_tokens, output_tokens }),
                provider_id: Some(conversation.provider_id.clone()),
                model: Some(conversation.model.clone()),
                created_at: now_iso(),
                stopped: false,
                error: Some(message.clone()),
                artifact_ids: None,
                context: None,
            };
            state.store.add_message(&conversation_id, assistant).await;
            guard.disarm();
            yield json!({"type": "error", "message": message});
            return;
        }

        let context_info = crate::models::ContextInfo {
            estimated_tokens: context.estimated_tokens,
            budget: context.budget,
            percent,
        };
        let assistant = ChatMessage {
            id: guard.message_id.clone(),
            role: "assistant".into(),
            content,
            attachments: None,
            thinking: if thinking.is_empty() { None } else { Some(thinking) },
            tool_calls: if tool_calls.is_empty() { None } else { Some(tool_calls) },
            tool_results: if tool_results.is_empty() { None } else { Some(tool_results) },
            steps: if steps.is_empty() { None } else { Some(steps) },
            usage: Some(UsageTokens { input_tokens, output_tokens }),
            provider_id: Some(conversation.provider_id.clone()),
            model: Some(conversation.model.clone()),
            created_at: now_iso(),
            stopped: false,
            error: None,
            artifact_ids: if artifact_ids.is_empty() { None } else { Some(artifact_ids) },
            context: Some(context_info),
        };
        state.store.add_message(&conversation_id, assistant.clone()).await;
        state.store.record_usage(input_tokens, output_tokens).await;
        guard.disarm();

        let updated = state.store.get_conversation(&conversation_id).await;
        let summary = updated.as_ref().map(summary_of).or_else(|| {
            Some(crate::models::ConversationSummary {
                id: conversation_id.clone(),
                title: conversation.title.clone(),
                provider_id: conversation.provider_id.clone(),
                model: conversation.model.clone(),
                project_id: conversation.project_id.clone(),
                pinned: false,
                archived: false,
                created_at: conversation.created_at.clone(),
                updated_at: now_iso(),
                message_count: conversation.messages.len() + 1,
                last_message_preview: None,
                is_sample: None,
            })
        });
        if let Some(summary) = summary {
            yield json!({"type": "title", "title": summary.title});
            yield json!({"type": "done", "message": assistant, "conversation": summary});
        }
    })
}

