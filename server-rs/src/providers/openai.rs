use super::sse::sse_frames;
use super::{
    LLMMessage, ProviderEvent, RuntimeProvider, StreamOptions,
    openai_endpoint, openai_models_endpoint, provider_error, read_error, status_hint,
};
use crate::error::AppResult;
use futures_util::StreamExt;
use futures_util::stream::BoxStream;
use serde_json::{Value, json};
use std::collections::HashMap;

pub struct OpenAIAdapter {
    rt: RuntimeProvider,
    client: reqwest::Client,
}

impl OpenAIAdapter {
    pub fn new(rt: RuntimeProvider, client: reqwest::Client) -> Self {
        Self { rt, client }
    }

    pub fn stream(&self, opts: StreamOptions) -> BoxStream<'static, AppResult<ProviderEvent>> {
        let rt = self.rt.clone();
        let client = self.client.clone();
        Box::pin(async_stream::try_stream! {
            let mut body = json!({
                "model": opts.model,
                "messages": to_openai_messages(&opts.messages),
                "stream": true,
                "temperature": opts.temperature,
                "max_tokens": opts.max_tokens,
            });
            if !opts.tools.is_empty() {
                body["tools"] = Value::Array(
                    opts.tools
                        .iter()
                        .map(|t| json!({
                            "type": "function",
                            "function": {
                                "name": t.name,
                                "description": t.description,
                                "parameters": t.parameters,
                            }
                        }))
                        .collect(),
                );
                body["tool_choice"] = json!("auto");
            }

            let mut req = client
                .post(openai_endpoint(&rt.base_url))
                .header("Content-Type", "application/json")
                .json(&body);
            if !rt.api_key.is_empty() {
                req = req.bearer_auth(&rt.api_key);
            }
            for (k, v) in &rt.headers {
                req = req.header(k.as_str(), v.as_str());
            }
            let response = req.send().await?;
            if !response.status().is_success() {
                let status = response.status();
                Err(provider_error(&rt.name, status, status_hint(status)))?;
            }

            let mut calls: HashMap<usize, (String, String, String)> = HashMap::new();
            let mut frames = sse_frames(response);
            while let Some(frame) = frames.next().await {
                let frame = frame?;
                let json: Value = match serde_json::from_str(&frame.data) {
                    Ok(v) => v,
                    Err(_) => continue,
                };
                if let Some(error) = json.get("error") {
                    let msg = error
                        .get("message")
                        .and_then(|m| m.as_str())
                        .unwrap_or("Provider stream error");
                    Err(provider_error(&rt.name, reqwest::StatusCode::BAD_GATEWAY, msg.to_string()))?;
                }
                if let Some(usage) = json.get("usage") {
                    yield ProviderEvent::Usage {
                        input: usage.get("prompt_tokens").and_then(|v| v.as_u64()),
                        output: usage.get("completion_tokens").and_then(|v| v.as_u64()),
                    };
                }
                let Some(choice) = json.get("choices").and_then(|c| c.get(0)) else {
                    continue;
                };
                let delta = choice.get("delta").or_else(|| choice.get("message"));
                let Some(delta) = delta else { continue };

                if let Some(text) = extract_text(delta.get("content")) {
                    if !text.is_empty() {
                        yield ProviderEvent::Text(text);
                    }
                }
                if let Some(reasoning) = delta
                    .get("reasoning_content")
                    .or_else(|| delta.get("reasoning"))
                    .and_then(|v| v.as_str())
                {
                    if !reasoning.is_empty() {
                        yield ProviderEvent::Thinking(reasoning.to_string());
                    }
                }
                if let Some(tool_calls) = delta.get("tool_calls").and_then(|v| v.as_array()) {
                    for (i, tc) in tool_calls.iter().enumerate() {
                        let index = tc.get("index").and_then(|v| v.as_u64()).unwrap_or(i as u64) as usize;
                        let entry = calls.entry(index).or_default();
                        if let Some(id) = tc.get("id").and_then(|v| v.as_str()) {
                            entry.0 = id.to_string();
                        }
                        if let Some(name) = tc.get("function").and_then(|f| f.get("name")).and_then(|v| v.as_str()) {
                            entry.1 = name.to_string();
                        }
                        if let Some(args) = tc.get("function").and_then(|f| f.get("arguments")).and_then(|v| v.as_str()) {
                            entry.2.push_str(args);
                        }
                    }
                }
            }

            let mut indices: Vec<usize> = calls.keys().copied().collect();
            indices.sort_unstable();
            for index in indices {
                let (id, name, args) = calls.remove(&index).unwrap_or_default();
                if name.is_empty() {
                    continue;
                }
                yield ProviderEvent::ToolCall {
                    id: if id.is_empty() { format!("call_{index}_{}", crate::util::now_unix()) } else { id },
                    name,
                    args: parse_args(&args),
                };
            }
        })
    }

    pub async fn list_models(&self) -> AppResult<Vec<String>> {
        let mut req = self.client.get(openai_models_endpoint(&self.rt.base_url));
        if !self.rt.api_key.is_empty() {
            req = req.bearer_auth(&self.rt.api_key);
        }
        for (k, v) in &self.rt.headers {
            req = req.header(k.as_str(), v.as_str());
        }
        let response = req.send().await?;
        if !response.status().is_success() {
            let status = response.status();
            let detail = read_error(response).await;
            return Err(provider_error(&self.rt.name, status, detail));
        }
        let json: Value = response.json().await?;
        let mut models: Vec<String> = json
            .get("data")
            .and_then(|v| v.as_array())
            .map(|items| {
                items
                    .iter()
                    .filter_map(|m| m.get("id").and_then(|v| v.as_str()).map(str::to_string))
                    .collect()
            })
            .unwrap_or_default();
        models.sort();
        Ok(models)
    }
}

fn to_openai_messages(messages: &[LLMMessage]) -> Vec<Value> {
    messages
        .iter()
        .map(|m| {
            if m.role == "tool" {
                return json!({
                    "role": "tool",
                    "tool_call_id": m.tool_call_id,
                    "content": m.content,
                });
            }
            if m.role == "assistant" {
                let mut msg = json!({
                    "role": "assistant",
                    "content": if m.content.is_empty() { Value::Null } else { Value::String(m.content.clone()) },
                });
                if !m.tool_calls.is_empty() {
                    msg["tool_calls"] = Value::Array(
                        m.tool_calls
                            .iter()
                            .map(|t| {
                                json!({
                                    "id": t.id,
                                    "type": "function",
                                    "function": {
                                        "name": t.name,
                                        "arguments": serde_json::to_string(&t.args).unwrap_or_else(|_| "{}".into()),
                                    }
                                })
                            })
                            .collect(),
                    );
                }
                return msg;
            }
            if m.role == "user" && !m.images.is_empty() {
                let mut parts = vec![];
                if !m.content.is_empty() {
                    parts.push(json!({ "type": "text", "text": m.content }));
                }
                for image in &m.images {
                    parts.push(json!({
                        "type": "image_url",
                        "image_url": { "url": format!("data:{};base64,{}", image.mime, image.data) }
                    }));
                }
                return json!({ "role": "user", "content": parts });
            }
            json!({ "role": m.role, "content": m.content })
        })
        .collect()
}

fn extract_text(content: Option<&Value>) -> Option<String> {
    let content = content?;
    if let Some(s) = content.as_str() {
        return Some(s.to_string());
    }
    if let Some(parts) = content.as_array() {
        let text = parts
            .iter()
            .filter_map(|p| {
                p.as_str()
                    .map(str::to_string)
                    .or_else(|| p.get("text").and_then(|t| t.as_str()).map(str::to_string))
            })
            .collect::<Vec<_>>()
            .join("");
        return Some(text);
    }
    None
}

fn parse_args(raw: &str) -> Value {
    if raw.trim().is_empty() {
        return json!({});
    }
    serde_json::from_str(raw).unwrap_or_else(|_| json!({ "_raw": raw }))
}

