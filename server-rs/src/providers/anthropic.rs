use super::sse::sse_frames;
use super::{
    LLMMessage, ProviderEvent, RuntimeProvider, StreamOptions, provider_error, read_error, status_hint,
};
use crate::error::AppResult;
use futures_util::StreamExt;
use futures_util::stream::BoxStream;
use serde_json::{Value, json};
use std::collections::HashMap;

pub struct AnthropicAdapter {
    rt: RuntimeProvider,
    client: reqwest::Client,
}

impl AnthropicAdapter {
    pub fn new(rt: RuntimeProvider, client: reqwest::Client) -> Self {
        Self { rt, client }
    }

    pub fn stream(&self, opts: StreamOptions) -> BoxStream<'static, AppResult<ProviderEvent>> {
        let rt = self.rt.clone();
        let client = self.client.clone();
        Box::pin(async_stream::try_stream! {
            let (system, messages) = to_anthropic_messages(&opts.messages);
            let mut body = json!({
                "model": opts.model,
                "max_tokens": opts.max_tokens,
                "temperature": opts.temperature,
                "messages": messages,
                "stream": true,
            });
            if !system.is_empty() {
                body["system"] = json!(system);
            }
            if !opts.tools.is_empty() {
                body["tools"] = Value::Array(
                    opts.tools
                        .iter()
                        .map(|t| json!({
                            "name": t.name,
                            "description": t.description,
                            "input_schema": t.parameters,
                        }))
                        .collect(),
                );
            }

            let mut req = client
                .post(anthropic_endpoint(&rt.base_url))
                .header("Content-Type", "application/json")
                .header("anthropic-version", "2023-06-01")
                .json(&body);
            if !rt.api_key.is_empty() {
                req = req.header("x-api-key", &rt.api_key);
            }
            for (k, v) in &rt.headers {
                req = req.header(k.as_str(), v.as_str());
            }
            let response = req.send().await?;
            if !response.status().is_success() {
                let status = response.status();
                Err(provider_error(&rt.name, status, status_hint(status)))?;
            }

            let mut tools: HashMap<usize, (String, String, String, Option<Value>)> = HashMap::new();
            let mut frames = sse_frames(response);
            while let Some(frame) = frames.next().await {
                let frame = frame?;
                let json: Value = match serde_json::from_str(&frame.data) {
                    Ok(v) => v,
                    Err(_) => continue,
                };
                let event_type = frame
                    .event
                    .as_deref()
                    .or_else(|| json.get("type").and_then(|v| v.as_str()))
                    .unwrap_or("");
                match event_type {
                    "message_start" => {
                        if let Some(usage) = json.get("message").and_then(|m| m.get("usage")) {
                            yield ProviderEvent::Usage {
                                input: usage.get("input_tokens").and_then(|v| v.as_u64()),
                                output: None,
                            };
                        }
                    }
                    "content_block_start" => {
                        let index = json.get("index").and_then(|v| v.as_u64()).unwrap_or(0) as usize;
                        let block = json.get("content_block").cloned().unwrap_or(Value::Null);
                        let block_type = block.get("type").and_then(|v| v.as_str()).unwrap_or("");
                        if block_type == "tool_use" {
                            tools.insert(
                                index,
                                (
                                    block.get("id").and_then(|v| v.as_str()).unwrap_or("").to_string(),
                                    block.get("name").and_then(|v| v.as_str()).unwrap_or("").to_string(),
                                    String::new(),
                                    block.get("input").cloned(),
                                ),
                            );
                        } else if block_type == "text" {
                            if let Some(text) = block.get("text").and_then(|v| v.as_str()) {
                                if !text.is_empty() {
                                    yield ProviderEvent::Text(text.to_string());
                                }
                            }
                        }
                    }
                    "content_block_delta" => {
                        let index = json.get("index").and_then(|v| v.as_u64()).unwrap_or(0) as usize;
                        let delta = json.get("delta").cloned().unwrap_or(Value::Null);
                        match delta.get("type").and_then(|v| v.as_str()).unwrap_or("") {
                            "text_delta" => {
                                if let Some(text) = delta.get("text").and_then(|v| v.as_str()) {
                                    yield ProviderEvent::Text(text.to_string());
                                }
                            }
                            "thinking_delta" => {
                                if let Some(text) = delta.get("thinking").and_then(|v| v.as_str()) {
                                    yield ProviderEvent::Thinking(text.to_string());
                                }
                            }
                            "input_json_delta" => {
                                if let Some(partial) = delta.get("partial_json").and_then(|v| v.as_str()) {
                                    if let Some(entry) = tools.get_mut(&index) {
                                        entry.2.push_str(partial);
                                    }
                                }
                            }
                            _ => {}
                        }
                    }
                    "content_block_stop" => {
                        let index = json.get("index").and_then(|v| v.as_u64()).unwrap_or(0) as usize;
                        if let Some((id, name, raw, input)) = tools.remove(&index) {
                            if !name.is_empty() {
                                let args = input
                                    .filter(|v| !v.is_null())
                                    .unwrap_or_else(|| parse_args(&raw));
                                yield ProviderEvent::ToolCall { id, name, args };
                            }
                        }
                    }
                    "message_delta" => {
                        if let Some(usage) = json.get("usage") {
                            yield ProviderEvent::Usage {
                                input: None,
                                output: usage.get("output_tokens").and_then(|v| v.as_u64()),
                            };
                        }
                    }
                    "error" => {
                        let msg = json
                            .get("error")
                            .and_then(|e| e.get("message"))
                            .and_then(|m| m.as_str())
                            .unwrap_or("Anthropic stream error");
                        Err(provider_error(&rt.name, reqwest::StatusCode::BAD_GATEWAY, msg.to_string()))?;
                    }
                    _ => {}
                }
            }
        })
    }

    pub async fn list_models(&self) -> AppResult<Vec<String>> {
        let mut req = self
            .client
            .get(anthropic_models_endpoint(&self.rt.base_url))
            .header("anthropic-version", "2023-06-01");
        if !self.rt.api_key.is_empty() {
            req = req.header("x-api-key", &self.rt.api_key);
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

fn anthropic_endpoint(base: &str) -> String {
    let b = base.trim_end_matches('/');
    if b.ends_with("/v1/messages") {
        b.to_string()
    } else if b.ends_with("/v1") {
        format!("{b}/messages")
    } else {
        format!("{b}/v1/messages")
    }
}

fn anthropic_models_endpoint(base: &str) -> String {
    let b = base.trim_end_matches('/');
    if b.ends_with("/v1/models") {
        b.to_string()
    } else if b.ends_with("/v1") {
        format!("{b}/models")
    } else {
        format!("{b}/v1/models")
    }
}

fn to_anthropic_messages(messages: &[LLMMessage]) -> (String, Vec<Value>) {
    let mut system_parts = vec![];
    let mut out: Vec<Value> = vec![];
    for m in messages {
        match m.role.as_str() {
            "system" => {
                if !m.content.is_empty() {
                    system_parts.push(m.content.clone());
                }
            }
            "tool" => {
                let block = json!({
                    "type": "tool_result",
                    "tool_use_id": m.tool_call_id,
                    "content": m.content,
                });
                if let Some(last) = out.last_mut() {
                    if last.get("role").and_then(|r| r.as_str()) == Some("user") {
                        if let Some(content) = last.get_mut("content").and_then(|c| c.as_array_mut()) {
                            content.push(block);
                            continue;
                        }
                    }
                }
                out.push(json!({ "role": "user", "content": [block] }));
            }
            "assistant" => {
                let mut blocks = vec![];
                if !m.content.is_empty() {
                    blocks.push(json!({ "type": "text", "text": m.content }));
                }
                for call in &m.tool_calls {
                    blocks.push(json!({
                        "type": "tool_use",
                        "id": call.id,
                        "name": call.name,
                        "input": call.args,
                    }));
                }
                if !blocks.is_empty() {
                    out.push(json!({ "role": "assistant", "content": blocks }));
                }
            }
            _ => {
                let mut blocks = vec![];
                if !m.content.is_empty() {
                    blocks.push(json!({ "type": "text", "text": m.content }));
                }
                for image in &m.images {
                    blocks.push(json!({
                        "type": "image",
                        "source": {
                            "type": "base64",
                            "media_type": image.mime,
                            "data": image.data,
                        }
                    }));
                }
                if !blocks.is_empty() {
                    out.push(json!({ "role": "user", "content": blocks }));
                }
            }
        }
    }
    (system_parts.join("\n\n"), out)
}

fn parse_args(raw: &str) -> Value {
    if raw.trim().is_empty() {
        return json!({});
    }
    serde_json::from_str(raw).unwrap_or_else(|_| json!({ "_raw": raw }))
}
