use super::sse::sse_frames;
use super::{
    LLMMessage, ProviderEvent, RuntimeProvider, StreamOptions, provider_error, read_error, status_hint,
};
use crate::error::AppResult;
use futures_util::StreamExt;
use futures_util::stream::BoxStream;
use serde_json::{Value, json};

pub struct GeminiAdapter {
    rt: RuntimeProvider,
    client: reqwest::Client,
}

impl GeminiAdapter {
    pub fn new(rt: RuntimeProvider, client: reqwest::Client) -> Self {
        Self { rt, client }
    }

    pub fn stream(&self, opts: StreamOptions) -> BoxStream<'static, AppResult<ProviderEvent>> {
        let rt = self.rt.clone();
        let client = self.client.clone();
        Box::pin(async_stream::try_stream! {
            let (system, contents) = to_gemini_contents(&opts.messages);
            let mut body = json!({
                "contents": contents,
                "generationConfig": {
                    "temperature": opts.temperature,
                    "maxOutputTokens": opts.max_tokens,
                },
            });
            if !system.is_empty() {
                body["systemInstruction"] = json!({ "parts": [{ "text": system }] });
            }
            if !opts.tools.is_empty() {
                body["tools"] = json!([{
                    "functionDeclarations": opts.tools.iter().map(|t| json!({
                        "name": t.name,
                        "description": t.description,
                        "parameters": sanitize_schema(&t.parameters),
                    })).collect::<Vec<_>>()
                }]);
            }

            let model = opts.model.trim_start_matches("models/");
            let encoded: String = url::form_urlencoded::byte_serialize(model.as_bytes()).collect();
            let mut url = format!(
                "{}/models/{}:streamGenerateContent?alt=sse",
                gemini_base(&rt.base_url),
                encoded
            );
            if !rt.api_key.is_empty() {
                url.push_str("&key=");
                url.push_str(&url::form_urlencoded::byte_serialize(rt.api_key.as_bytes()).collect::<String>());
            }
            let mut req = client
                .post(&url)
                .header("Content-Type", "application/json")
                .json(&body);
            for (k, v) in &rt.headers {
                req = req.header(k.as_str(), v.as_str());
            }
            let response = req.send().await?;
            if !response.status().is_success() {
                let status = response.status();
                Err(provider_error(&rt.name, status, status_hint(status)))?;
            }

            let mut frames = sse_frames(response);
            let mut call_index = 0usize;
            while let Some(frame) = frames.next().await {
                let frame = frame?;
                let json: Value = match serde_json::from_str(&frame.data) {
                    Ok(v) => v,
                    Err(_) => continue,
                };
                if let Some(error) = json.get("error") {
                    let msg = error.get("message").and_then(|m| m.as_str()).unwrap_or("Gemini stream error");
                    Err(provider_error(&rt.name, reqwest::StatusCode::BAD_GATEWAY, msg.to_string()))?;
                }
                if let Some(block) = json
                    .get("promptFeedback")
                    .and_then(|p| p.get("blockReason"))
                    .and_then(|b| b.as_str())
                {
                    Err(provider_error(&rt.name, reqwest::StatusCode::BAD_GATEWAY, format!("Blocked: {block}")))?;
                }
                if let Some(usage) = json.get("usageMetadata") {
                    yield ProviderEvent::Usage {
                        input: usage.get("promptTokenCount").and_then(|v| v.as_u64()),
                        output: usage.get("candidatesTokenCount").and_then(|v| v.as_u64()),
                    };
                }
                let Some(parts) = json
                    .get("candidates")
                    .and_then(|c| c.get(0))
                    .and_then(|c| c.get("content"))
                    .and_then(|c| c.get("parts"))
                    .and_then(|p| p.as_array())
                else {
                    continue;
                };
                for part in parts {
                    if let Some(text) = part.get("text").and_then(|v| v.as_str()) {
                        if part.get("thought").and_then(|v| v.as_bool()).unwrap_or(false) {
                            yield ProviderEvent::Thinking(text.to_string());
                        } else {
                            yield ProviderEvent::Text(text.to_string());
                        }
                    }
                    if let Some(call) = part.get("functionCall") {
                        let name = call.get("name").and_then(|v| v.as_str()).unwrap_or("");
                        if name.is_empty() {
                            continue;
                        }
                        call_index += 1;
                        yield ProviderEvent::ToolCall {
                            id: format!("call_{}_{}", name, call_index),
                            name: name.to_string(),
                            args: call.get("args").cloned().unwrap_or_else(|| json!({})),
                        };
                    }
                }
            }
        })
    }

    pub async fn list_models(&self) -> AppResult<Vec<String>> {
        let mut mut_url = format!("{}/models", gemini_base(&self.rt.base_url));
        if !self.rt.api_key.is_empty() {
            mut_url.push_str("?key=");
            mut_url.push_str(
                &url::form_urlencoded::byte_serialize(self.rt.api_key.as_bytes()).collect::<String>(),
            );
        }
        let mut req = self.client.get(mut_url);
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
            .get("models")
            .and_then(|v| v.as_array())
            .map(|items| {
                items
                    .iter()
                    .filter_map(|m| {
                        m.get("name")
                            .and_then(|v| v.as_str())
                            .map(|n| n.trim_start_matches("models/").to_string())
                    })
                    .collect()
            })
            .unwrap_or_default();
        models.sort();
        Ok(models)
    }
}

fn gemini_base(base: &str) -> String {
    let b = base.trim_end_matches('/');
    if b.is_empty() {
        return "https://generativelanguage.googleapis.com/v1beta".into();
    }
    if b.ends_with("/v1beta") || b.ends_with("/v1") {
        b.to_string()
    } else {
        format!("{b}/v1beta")
    }
}

fn to_gemini_contents(messages: &[LLMMessage]) -> (String, Vec<Value>) {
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
                let name = m.tool_name.clone().unwrap_or_else(|| "tool".into());
                let part = json!({
                    "functionResponse": {
                        "name": name,
                        "response": { "result": m.content },
                    }
                });
                push_parts(&mut out, "user", vec![part]);
            }
            "assistant" => {
                let mut parts = vec![];
                if !m.content.is_empty() {
                    parts.push(json!({ "text": m.content }));
                }
                for call in &m.tool_calls {
                    parts.push(json!({
                        "functionCall": { "name": call.name, "args": call.args }
                    }));
                }
                if !parts.is_empty() {
                    push_parts(&mut out, "model", parts);
                }
            }
            _ => {
                let mut parts = vec![];
                if !m.content.is_empty() {
                    parts.push(json!({ "text": m.content }));
                }
                for image in &m.images {
                    parts.push(json!({
                        "inlineData": { "mimeType": image.mime, "data": image.data }
                    }));
                }
                if !parts.is_empty() {
                    push_parts(&mut out, "user", parts);
                }
            }
        }
    }
    (system_parts.join("\n\n"), out)
}

fn push_parts(out: &mut Vec<Value>, role: &str, parts: Vec<Value>) {
    if let Some(last) = out.last_mut() {
        if last.get("role").and_then(|r| r.as_str()) == Some(role) {
            if let Some(existing) = last.get_mut("parts").and_then(|p| p.as_array_mut()) {
                existing.extend(parts);
                return;
            }
        }
    }
    out.push(json!({ "role": role, "parts": parts }));
}

fn sanitize_schema(schema: &Value) -> Value {
    match schema {
        Value::Object(map) => {
            let mut out = serde_json::Map::new();
            for (k, v) in map {
                if matches!(
                    k.as_str(),
                    "additionalProperties" | "$schema" | "title" | "default" | "examples"
                ) {
                    continue;
                }
                out.insert(k.clone(), sanitize_schema(v));
            }
            Value::Object(out)
        }
        Value::Array(items) => Value::Array(items.iter().map(sanitize_schema).collect()),
        other => other.clone(),
    }
}
