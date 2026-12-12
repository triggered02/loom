pub mod anthropic;
pub mod demo;
pub mod gemini;
pub mod openai;
pub mod sse;

use crate::error::{AppError, AppResult};
use crate::models::{ProviderKind, ProviderRecord};
use futures_util::stream::BoxStream;
use futures_util::StreamExt;
use serde_json::Value;
use std::collections::HashMap;

#[derive(Debug, Clone)]
pub struct LLMImage {
    pub mime: String,
    pub data: String,
}

#[derive(Debug, Clone)]
pub struct LLMMessage {
    pub role: String,
    pub content: String,
    pub images: Vec<LLMImage>,
    pub tool_calls: Vec<ToolCallMsg>,
    pub tool_call_id: Option<String>,
    pub tool_name: Option<String>,
}

#[derive(Debug, Clone)]
pub struct ToolCallMsg {
    pub id: String,
    pub name: String,
    pub args: Value,
}

impl LLMMessage {
    pub fn text(role: &str, content: impl Into<String>) -> Self {
        Self {
            role: role.into(),
            content: content.into(),
            images: vec![],
            tool_calls: vec![],
            tool_call_id: None,
            tool_name: None,
        }
    }

    pub fn tool_result(id: &str, name: &str, content: impl Into<String>) -> Self {
        Self {
            role: "tool".into(),
            content: content.into(),
            images: vec![],
            tool_calls: vec![],
            tool_call_id: Some(id.into()),
            tool_name: Some(name.into()),
        }
    }
}

#[derive(Debug, Clone)]
pub struct ToolDef {
    pub name: String,
    pub description: String,
    pub parameters: Value,
}

#[derive(Debug, Clone)]
pub struct RuntimeProvider {
    pub name: String,
    pub kind: ProviderKind,
    pub base_url: String,
    pub api_key: String,
    pub headers: HashMap<String, String>,
}

impl RuntimeProvider {
    pub fn from_record(record: &ProviderRecord, api_key: String) -> Self {
        Self {

            name: record.name.clone(),
            kind: record.kind.clone(),
            base_url: record.base_url.clone(),
            api_key,
            headers: record.headers.clone(),
        }
    }
}

#[derive(Debug, Clone)]
pub struct StreamOptions {
    pub model: String,
    pub messages: Vec<LLMMessage>,
    pub tools: Vec<ToolDef>,
    pub temperature: f32,
    pub max_tokens: u32,
}

#[derive(Debug, Clone)]
pub enum ProviderEvent {
    Text(String),
    Thinking(String),
    ToolCall { id: String, name: String, args: Value },
    Usage { input: Option<u64>, output: Option<u64> },
}

#[derive(Debug, Clone, Default)]
pub struct Completion {
    pub text: String,
    pub thinking: String,
    pub usage: Option<(Option<u64>, Option<u64>)>,
}

pub enum Adapter {
    OpenAI(openai::OpenAIAdapter),
    Anthropic(anthropic::AnthropicAdapter),
    Gemini(gemini::GeminiAdapter),
    Demo(demo::DemoAdapter),
}

impl Adapter {
    pub fn new(rt: RuntimeProvider, client: reqwest::Client) -> Self {
        match rt.kind {
            ProviderKind::OpenAI => Self::OpenAI(openai::OpenAIAdapter::new(rt, client)),
            ProviderKind::Anthropic => Self::Anthropic(anthropic::AnthropicAdapter::new(rt, client)),
            ProviderKind::Gemini => Self::Gemini(gemini::GeminiAdapter::new(rt, client)),
            ProviderKind::Demo => Self::Demo(demo::DemoAdapter::new()),
        }
    }

    pub fn stream(&self, opts: StreamOptions) -> BoxStream<'static, AppResult<ProviderEvent>> {
        match self {
            Self::OpenAI(a) => a.stream(opts),
            Self::Anthropic(a) => a.stream(opts),
            Self::Gemini(a) => a.stream(opts),
            Self::Demo(a) => a.stream(opts),
        }
    }

    pub async fn complete(
        &self,
        model: &str,
        system: &str,
        prompt: &str,
        temperature: f32,
        max_tokens: u32,
    ) -> AppResult<Completion> {
        let mut messages = vec![];
        if !system.is_empty() {
            messages.push(LLMMessage::text("system", system));
        }
        messages.push(LLMMessage::text("user", prompt));
        let mut stream = self.stream(StreamOptions {
            model: model.to_string(),
            messages,
            tools: vec![],
            temperature,
            max_tokens,
        });
        let mut out = Completion::default();
        while let Some(event) = stream.next().await {
            match event? {
                ProviderEvent::Text(t) => out.text.push_str(&t),
                ProviderEvent::Thinking(t) => out.thinking.push_str(&t),
                ProviderEvent::Usage { input, output } => out.usage = Some((input, output)),
                ProviderEvent::ToolCall { .. } => {}
            }
        }
        Ok(out)
    }

    pub async fn list_models(&self) -> AppResult<Vec<String>> {
        match self {
            Self::OpenAI(a) => a.list_models().await,
            Self::Anthropic(a) => a.list_models().await,
            Self::Gemini(a) => a.list_models().await,
            Self::Demo(_) => Ok(vec!["pocket-demo".into()]),
        }
    }

    pub async fn test(&self, model: &str) -> AppResult<(String, u64)> {
        let started = std::time::Instant::now();
        let result = self
            .complete(
                model,
                "You are a connection test. Reply with exactly OK and nothing else.",
                "Reply with exactly: OK",
                0.0,
                8,
            )
            .await?;
        let text = if result.text.trim().is_empty() {
            "(empty)".to_string()
        } else {
            result.text.trim().chars().take(40).collect::<String>()
        };
        Ok((
            format!("Connected. Model replied: {}", text),
            started.elapsed().as_millis() as u64,
        ))
    }
}

pub fn openai_endpoint(base: &str) -> String {
    let b = base.trim_end_matches('/');
    if b.ends_with("/chat/completions") {
        b.to_string()
    } else if b.ends_with("/v1") || b.ends_with("/openai/v1") {
        format!("{b}/chat/completions")
    } else {
        format!("{b}/v1/chat/completions")
    }
}

pub fn openai_models_endpoint(base: &str) -> String {
    let b = base.trim_end_matches('/');
    if b.ends_with("/models") {
        b.to_string()
    } else if b.ends_with("/v1") || b.ends_with("/openai/v1") {
        format!("{b}/models")
    } else {
        format!("{b}/v1/models")
    }
}

pub async fn read_error(response: reqwest::Response) -> String {
    let status = response.status();
    let text = response.text().await.unwrap_or_default();
    if let Ok(json) = serde_json::from_str::<Value>(&text) {
        if let Some(msg) = json
            .get("error")
            .and_then(|e| e.get("message"))
            .and_then(|m| m.as_str())
        {
            return msg.to_string();
        }
        if let Some(msg) = json.get("message").and_then(|m| m.as_str()) {
            return msg.to_string();
        }
        if let Some(err) = json.get("error").and_then(|m| m.as_str()) {
            return err.to_string();
        }
    }
    if text.trim().is_empty() {
        format!("HTTP {status}")
    } else {
        text.chars().take(500).collect()
    }
}

pub fn provider_error(name: &str, status: reqwest::StatusCode, detail: String) -> AppError {
    AppError::new(
        axum::http::StatusCode::BAD_GATEWAY,
        format!("{name} returned {status}"),
    )
    .with_detail(detail)
}

pub fn status_hint(status: reqwest::StatusCode) -> String {
    match status.as_u16() {
        401 | 403 => "Authentication failed. Check the API key and provider permissions.".into(),
        404 => "Endpoint or model not found. Check the base URL and model name.".into(),
        429 => "Rate limit or quota exceeded. Wait a moment and retry.".into(),
        500..=599 => "The provider had a server error. Try again.".into(),
        _ => format!("HTTP {status}"),
    }
}
