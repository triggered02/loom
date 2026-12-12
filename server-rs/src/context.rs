use crate::config::config;
use crate::error::{AppError, AppResult};
use crate::models::{ChatMessage, Conversation, Memory, Project, Settings, Skill};
use crate::providers::{Adapter, LLMImage, LLMMessage};
use crate::skills::{match_skills, skill_catalog_prompt};
use crate::store::Store;
use crate::util::{estimate_tokens, now_iso, truncate_chars};
use base64::Engine;
use base64::engine::general_purpose::STANDARD;

pub struct ContextBundle {
    pub messages: Vec<LLMMessage>,
    pub estimated_tokens: u64,
    pub budget: u64,
}

pub fn model_context_window(model: &str) -> u64 {
    let m = model.to_lowercase();
    if m.contains("claude") {
        200_000
    } else if m.contains("gemini") {
        1_000_000
    } else if m.contains("gpt-4.1") || m.contains("gpt-5") {
        1_000_000
    } else if m.contains("gpt-4o") || m.contains("o3") || m.contains("o4") {
        128_000
    } else if m.contains("deepseek") {
        128_000
    } else if m.contains("llama") || m.contains("qwen") || m.contains("mistral") {
        128_000
    } else if m.contains("pocket-demo") {
        32_000
    } else {
        128_000
    }
}

pub fn token_budget(model: &str, settings: &Settings) -> u64 {
    let ratio = settings.context_budget.clamp(0.25, 0.9) as f64;
    let window = model_context_window(model);
    ((window as f64 * ratio) as u64)
        .saturating_sub(settings.max_output_tokens as u64)
        .max(1_200)
}

pub fn build_context(
    conversation: &Conversation,
    settings: &Settings,
    skills: &[Skill],
    memories: &[Memory],
    project: Option<&Project>,
) -> ContextBundle {
    let mut system = String::new();
    system.push_str(
        "You are an AI assistant running in Loom, a private client.\n\
         Your identity comes from the model weights actually serving this conversation. Do not claim to be Claude, Anthropic, OpenAI, or any other model or vendor unless that is the model configured here. If asked who you are, answer honestly from the configured model; never invent a different identity.\n\
         Be warm, direct, and precise. Prefer short paragraphs over walls of text.\n\
         Use Markdown. Use LaTeX for math: inline `$...$`, display `$$...$$`.\n\
         When a tool would make the answer more accurate, call it instead of guessing.\n\
         If a task matches one of the available skills, call `use_skill` BEFORE answering, then follow its instructions.\n\
         Never invent constants, sources, URLs, or API results. After a tool result, incorporate it and finish the answer.\n",
    );
    system.push_str(&format!(
        "\nCurrent date: {}\nConfigured model: {}\n",
        now_iso().chars().take(10).collect::<String>(),
        conversation.model
    ));
    if !settings.user_name.trim().is_empty() {
        system.push_str(&format!("The user's name is {}.\n", settings.user_name.trim()));
    }
    if let Some(project) = project {
        system.push_str(&format!(
            "\nProject: {}\nProject instructions:\n{}\n",
            project.name, project.instructions
        ));
    }
    if !memories.is_empty() {
        system.push_str("\nThings you remember about the user:\n");
        for memory in memories {
            system.push_str(&format!("- {}\n", memory.text));
        }
    }
    if !skills.is_empty() {
        system.push_str("\nAvailable skills:\n");
        system.push_str(&skill_catalog_prompt(skills));
        system.push('\n');
        if settings.auto_skills {
            let likely = match_skills(
                conversation
                    .messages
                    .iter()
                    .rev()
                    .find(|m| m.role == "user")
                    .map(|m| m.content.as_str())
                    .unwrap_or(""),
                skills,
                2,
            );
            if !likely.is_empty() {
                system.push_str(&format!(
                    "Likely relevant skill(s) for the latest message: {}. If useful, load one with `use_skill`.\n",
                    likely
                        .iter()
                        .map(|s| s.name.as_str())
                        .collect::<Vec<_>>()
                        .join(", ")
                ));
            }
        }
    }
    if !settings.system_prompt.trim().is_empty() {
        system.push_str("\nAdditional user instructions:\n");
        system.push_str(settings.system_prompt.trim());
        system.push('\n');
    }

    let budget = token_budget(&conversation.model, settings);
    let mut messages: Vec<LLMMessage> = vec![];
    let mut used = estimate_tokens(&system);

    if let Some(summary) = &conversation.summary {
        let summary_msg = format!("Summary of earlier conversation:\n{summary}");
        used += estimate_tokens(&summary_msg);
        messages.push(LLMMessage::text("system", summary_msg));
    }

    let history_start = conversation
        .summary_through
        .as_ref()
        .and_then(|id| conversation.messages.iter().position(|m| &m.id == id))
        .map(|i| i + 1)
        .unwrap_or(0);

    let history = &conversation.messages[history_start..];
    let mut selected: Vec<(u64, LLMMessage)> = vec![];
    for msg in history {
        if msg.role == "system" {
            continue;
        }
        if msg.role == "assistant" && msg.content.trim().is_empty() {
            continue;
        }
        if let Some(llm) = to_llm_message(msg) {
            let mut cost = estimate_tokens(&llm.content);
            cost += llm.images.len() as u64 * 900;
            selected.push((cost, llm));
        }
    }

    let mut kept: Vec<LLMMessage> = vec![];
    for (cost, msg) in selected.into_iter().rev() {
        if used + cost > budget && !kept.is_empty() {
            continue;
        }
        used += cost;
        kept.push(msg);
    }
    kept.reverse();
    messages.extend(kept);
    messages.insert(0, LLMMessage::text("system", system));

    let estimated_tokens = used.max(1);
    ContextBundle {
        messages,
        estimated_tokens,
        budget,
    }
}

fn to_llm_message(msg: &ChatMessage) -> Option<LLMMessage> {
    let mut content = msg.content.clone();
    let mut images = vec![];
    if let Some(attachments) = &msg.attachments {
        for attachment in attachments {
            if attachment.kind == "image" {
                let path = config().upload_dir.join(&attachment.id);
                if let Ok(bytes) = std::fs::read(&path) {
                    images.push(LLMImage {
                        mime: attachment.mime.clone(),
                        data: STANDARD.encode(bytes),
                    });
                }
            } else {
                let text = attachment
                    .text
                    .clone()
                    .or_else(|| {
                        std::fs::read_to_string(config().upload_dir.join(&attachment.id)).ok()
                    })
                    .unwrap_or_default();
                if !text.is_empty() {
                    content.push_str(&format!(
                        "\n\n<attached_file name=\"{}\">\n{}\n</attached_file>",
                        attachment.name,
                        truncate_chars(&text, 40_000)
                    ));
                }
            }
        }
    }
    if content.trim().is_empty() && images.is_empty() {
        return None;
    }
    Some(LLMMessage {
        role: msg.role.clone(),
        content,
        images,
        tool_calls: vec![],
        tool_call_id: None,
        tool_name: None,
    })
}

pub async fn compact_conversation(
    store: &Store,
    adapter: &Adapter,
    conversation: &Conversation,
    keep_recent: usize,
) -> AppResult<Option<String>> {
    if conversation.messages.len() <= keep_recent + 2 {
        return Ok(None);
    }
    let split = conversation.messages.len() - keep_recent;
    let older = &conversation.messages[..split];
    if older.is_empty() {
        return Ok(None);
    }
    let mut transcript = String::new();
    if let Some(previous) = &conversation.summary {
        transcript.push_str(&format!("Previous summary:\n{previous}\n\n"));
    }
    for msg in older {
        let label = if msg.role == "user" { "User" } else { "Assistant" };
        if msg.content.trim().is_empty() {
            continue;
        }
        transcript.push_str(&format!("{label}: {}\n\n", truncate_chars(&msg.content, 4_000)));
    }
    if transcript.trim().is_empty() {
        return Ok(None);
    }
    let prompt = format!(
        "Summarize the following conversation for future context. Preserve facts, names, decisions, equations, constraints, and open questions. Write 120-250 words, no preamble.\n\n{transcript}"
    );
    let result = adapter
        .complete(
            &conversation.model,
            "You are a precise conversation summarizer. Output only the summary.",
            &prompt,
            0.2,
            700,
        )
        .await?;
    let summary = result.text.trim().to_string();
    if summary.is_empty() {
        return Err(AppError::internal("Summarizer returned an empty result"));
    }
    let through = older.last().map(|m| m.id.clone()).unwrap_or_default();
    store
        .update_conversation(
            &conversation.id,
            crate::store::UpdateConversation {
                summary: Some(summary.clone()),
                summary_through: Some(through),
                compacted_at: Some(now_iso()),
                ..Default::default()
            },
        )
        .await;
    Ok(Some(summary))
}
