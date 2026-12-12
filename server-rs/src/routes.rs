use crate::agent::run_agent;
use crate::config::config;
use crate::context::compact_conversation;
use crate::error::{AppError, AppResult};
use crate::models::*;
use crate::skills::{get_skills, sanitize_skill};
use crate::state::AppState;
use crate::store::UpdateConversation;
use crate::util::{file_ext, is_image_mime, is_text_mime, new_id, now_iso, truncate_chars};
use axum::body::Bytes;
use axum::extract::{
    ConnectInfo, DefaultBodyLimit, Multipart, Path, Query, State,
};
use axum::http::{StatusCode, Uri};
use axum::middleware::{self, Next};
use axum::response::sse::{Event, KeepAlive, Sse};
use axum::response::{IntoResponse, Response};
use axum::routing::{delete, get, patch, post};
use axum::{Json, Router};
use futures_util::StreamExt;
use serde_json::{Value, json};
use std::convert::Infallible;
use std::net::SocketAddr;
use std::time::{Duration, Instant};
use subtle::ConstantTimeEq;
use tower_http::cors::{Any, CorsLayer};

pub fn router(state: AppState) -> Router {
    let api = Router::new()
        .route("/health", get(health))
        .route("/pair", post(pair))
        .route("/bootstrap", get(bootstrap))
        .route("/conversations", get(list_conversations).post(create_conversation))
        .route(
            "/conversations/{id}",
            get(get_conversation)
                .patch(update_conversation)
                .delete(delete_conversation),
        )
        .route("/conversations/{id}/messages", post(send_message))
        .route("/conversations/{id}/compact", post(compact))
        .route("/conversations/{id}/title", post(generate_title))
        .route("/search", get(search))
        .route("/providers", get(list_providers).post(create_provider))
        .route(
            "/providers/{id}",
            patch(update_provider).delete(delete_provider),
        )
        .route("/providers/{id}/test", post(test_provider))
        .route("/providers/{id}/models", get(provider_models))
        .route("/skills", get(list_skills).post(create_skill))
        .route("/skills/{name}", patch(update_skill).delete(delete_skill))
        .route("/settings", patch(update_settings))
        .route("/projects", get(list_projects).post(create_project))
        .route(
            "/projects/{id}",
            patch(update_project).delete(delete_project),
        )
        .route("/artifacts", get(list_artifacts))
        .route("/artifacts/{id}", delete(delete_artifact))
        .route("/memories", get(list_memories).post(create_memory))
        .route("/memories/{id}", delete(delete_memory))
        .route("/files", post(upload_file))
        .route("/export", get(export_data))
        .route("/reset", post(reset_all))
        .route("/samples", delete(remove_samples))
        .route("/usage", get(usage))
        .layer(DefaultBodyLimit::max(14 * 1024 * 1024))
        .layer(middleware::from_fn_with_state(state.clone(), auth))
        .with_state(state);

    Router::new()
        .nest("/api", api)
        .layer(
            CorsLayer::new()
                .allow_origin(Any)
                .allow_methods(Any)
                .allow_headers(Any),
        )
}

async fn auth(
    State(_state): State<AppState>,
    ConnectInfo(addr): ConnectInfo<SocketAddr>,
    req: axum::extract::Request,
    next: Next,
) -> Response {
    let path = req.uri().path();
    if path.ends_with("/health") || path.ends_with("/pair") {
        return next.run(req).await;
    }
    if addr.ip().is_loopback() || std::env::var("POCKET_AUTH_DISABLED").ok().as_deref() == Some("1") {
        return next.run(req).await;
    }
    let token = token_from_request(&req);
    let expected = config().access_token.as_bytes();
    let ok = token
        .as_deref()
        .map(|t| t.as_bytes().ct_eq(expected).into())
        .unwrap_or(false);
    if ok {
        next.run(req).await
    } else {
        AppError::unauthorized("Pair this device with the code shown in the server terminal.")
            .into_response()
    }
}

fn token_from_request(req: &axum::extract::Request) -> Option<String> {
    if let Some(value) = req.headers().get("authorization").and_then(|v| v.to_str().ok()) {
        if let Some(rest) = value.strip_prefix("Bearer ") {
            return Some(rest.trim().to_string());
        }
    }
    if let Some(value) = req.headers().get("x-pocket-token").and_then(|v| v.to_str().ok()) {
        return Some(value.trim().to_string());
    }
    query_param(req.uri(), "token")
}

fn query_param(uri: &Uri, key: &str) -> Option<String> {
    let query = uri.query()?;
    url::form_urlencoded::parse(query.as_bytes())
        .find(|(k, _)| k == key)
        .map(|(_, v)| v.to_string())
}

async fn health(State(state): State<AppState>) -> Json<Value> {
    Json(json!({
        "ok": true,
        "version": config().version,
        "demoOnly": state.server_info().await.demo_only,
    }))
}

async fn pair(
    State(state): State<AppState>,
    ConnectInfo(addr): ConnectInfo<SocketAddr>,
    Json(body): Json<PairRequest>,
) -> AppResult<Json<Value>> {
    let ip = addr.ip();
    let mut attempts = state.pair_attempts.lock().await;
    let entry = attempts.entry(ip).or_insert((0, Instant::now()));
    if entry.1.elapsed() > Duration::from_secs(300) {
        *entry = (0, Instant::now());
    }
    if entry.0 >= 10 {
        return Err(AppError::new(
            StatusCode::TOO_MANY_REQUESTS,
            "Too many pairing attempts. Wait five minutes.",
        ));
    }
    entry.0 += 1;
    drop(attempts);
    if body.code.trim() != config().pair_code {
        return Err(AppError::unauthorized("That pairing code is not correct."));
    }
    Ok(Json(json!({ "token": config().access_token })))
}

async fn bootstrap(State(state): State<AppState>) -> Json<Bootstrap> {
    Json(state.bootstrap().await)
}

async fn list_conversations(
    State(state): State<AppState>,
    Query(query): Query<std::collections::HashMap<String, String>>,
) -> Json<Vec<ConversationSummary>> {
    let include = query
        .get("includeArchived")
        .map(|v| v == "1" || v == "true")
        .unwrap_or(false);
    Json(state.store.list_conversations(include).await)
}

async fn create_conversation(
    State(state): State<AppState>,
    Json(body): Json<Value>,
) -> AppResult<Json<Conversation>> {
    let title = body.get("title").and_then(|v| v.as_str()).map(str::to_string);
    let provider_id = body
        .get("providerId")
        .and_then(|v| v.as_str())
        .map(str::to_string);
    let model = body.get("model").and_then(|v| v.as_str()).map(str::to_string);
    let project_id = body
        .get("projectId")
        .and_then(|v| v.as_str())
        .map(str::to_string);
    let conversation = state
        .store
        .create_conversation(title, provider_id, model, project_id, false)
        .await;
    Ok(Json(conversation))
}

async fn get_conversation(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> AppResult<Json<Conversation>> {
    state
        .store
        .get_conversation(&id)
        .await
        .map(Json)
        .ok_or_else(|| AppError::not_found("Conversation not found"))
}

async fn update_conversation(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Json(body): Json<UpdateConversation>,
) -> AppResult<Json<Conversation>> {
    state
        .store
        .update_conversation(&id, body)
        .await
        .map(Json)
        .ok_or_else(|| AppError::not_found("Conversation not found"))
}

async fn delete_conversation(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> Json<Value> {
    Json(json!({ "ok": state.store.delete_conversation(&id).await }))
}

async fn send_message(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Json(body): Json<ChatRequest>,
) -> AppResult<Response> {
    let mut conversation = state
        .store
        .get_conversation(&id)
        .await
        .ok_or_else(|| AppError::not_found("Conversation not found"))?;

    let provider_id = body
        .provider_id
        .clone()
        .unwrap_or_else(|| conversation.provider_id.clone());
    let provider = state
        .store
        .get_provider(&provider_id)
        .await
        .ok_or_else(|| AppError::bad_request("Provider not found"))?;
    let model = body
        .model
        .clone()
        .or_else(|| {
            if provider_id != conversation.provider_id {
                Some(provider.default_model.clone())
            } else {
                None
            }
        })
        .unwrap_or_else(|| conversation.model.clone());
    conversation = state
        .store
        .update_conversation(
            &id,
            UpdateConversation {
                provider_id: Some(provider_id),
                model: Some(model),
                project_id: body.project_id.clone(),
                ..Default::default()
            },
        )
        .await
        .ok_or_else(|| AppError::not_found("Conversation not found"))?;

    let user_message = if body.regenerate && body.content.trim().is_empty() {
        state.store.remove_last_assistant(&id).await;
        conversation
            .messages
            .iter()
            .rev()
            .find(|m| m.role == "user")
            .cloned()
            .ok_or_else(|| AppError::bad_request("Nothing to regenerate"))?
    } else {
        if body.content.trim().is_empty() && body.attachments.is_empty() {
            return Err(AppError::bad_request("Message is empty"));
        }
        let message = ChatMessage {
            id: new_id(),
            role: "user".into(),
            content: body.content.trim().to_string(),
            attachments: if body.attachments.is_empty() {
                None
            } else {
                Some(body.attachments.clone())
            },
            thinking: None,
            tool_calls: None,
            tool_results: None,
            steps: None,
            usage: None,
            provider_id: None,
            model: None,
            created_at: now_iso(),
            stopped: false,
            error: None,
            artifact_ids: None,
            context: None,
        };
        state
            .store
            .add_message(&id, message.clone())
            .await
            .ok_or_else(|| AppError::not_found("Conversation not found"))?;
        message
    };

    let stream = run_agent(state, id, user_message).map(|value| {
        Ok::<Event, Infallible>(Event::default().data(value.to_string()))
    });
    Ok(Sse::new(stream)
        .keep_alive(KeepAlive::new().interval(Duration::from_secs(15)))
        .into_response())
}

async fn compact(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> AppResult<Json<Value>> {
    let conversation = state
        .store
        .get_conversation(&id)
        .await
        .ok_or_else(|| AppError::not_found("Conversation not found"))?;
    let (adapter, _) = state.adapter_for(&conversation.provider_id).await?;
    let summary = compact_conversation(&state.store, &adapter, &conversation, 6).await?;
    let updated = state.store.get_conversation(&id).await;
    Ok(Json(json!({
        "summary": summary,
        "conversation": updated,
    })))
}

async fn generate_title(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> AppResult<Json<Value>> {
    let conversation = state
        .store
        .get_conversation(&id)
        .await
        .ok_or_else(|| AppError::not_found("Conversation not found"))?;
    let (adapter, _) = state.adapter_for(&conversation.provider_id).await?;
    let mut transcript = String::new();
    for message in conversation.messages.iter().take(8) {
        let role = if message.role == "user" { "User" } else { "Assistant" };
        transcript.push_str(&format!("{role}: {}\n", truncate_chars(&message.content, 700)));
    }
    let result = adapter
        .complete(
            &conversation.model,
            "You generate short conversation titles. Output only the title, 2-6 words, no quotes, no punctuation at the end.",
            &format!("Write a title for this conversation:\n\n{transcript}"),
            0.3,
            24,
        )
        .await?;
    let mut title = result
        .text
        .lines()
        .next()
        .unwrap_or("")
        .trim()
        .trim_matches('"')
        .to_string();
    if title.is_empty() {
        title = fallback_title(&transcript);
    }
    title = title.chars().take(60).collect();
    state
        .store
        .update_conversation(
            &id,
            UpdateConversation {
                title: Some(title.clone()),
                ..Default::default()
            },
        )
        .await;
    Ok(Json(json!({ "title": title })))
}

async fn search(
    State(state): State<AppState>,
    Query(query): Query<std::collections::HashMap<String, String>>,
) -> Json<Vec<SearchHit>> {
    let q = query.get("q").cloned().unwrap_or_default();
    Json(state.store.search(&q).await)
}

async fn list_providers(State(state): State<AppState>) -> Json<Vec<ProviderPublic>> {
    Json(state.store.providers_public().await)
}

async fn create_provider(
    State(state): State<AppState>,
    Json(mut body): Json<ProviderInput>,
) -> AppResult<Json<ProviderPublic>> {
    if body.name.trim().is_empty() {
        return Err(AppError::bad_request("Provider name is required"));
    }
    if body.kind != ProviderKind::Demo && body.base_url.trim().is_empty() {
        body.base_url = match body.kind {
            ProviderKind::OpenAI => "https://api.openai.com/v1".into(),
            ProviderKind::Anthropic => "https://api.anthropic.com".into(),
            ProviderKind::Gemini => "https://generativelanguage.googleapis.com".into(),
            ProviderKind::Demo => String::new(),
        };
    }
    let provider = state.store.add_provider(body).await;
    let settings = state.store.settings().await;
    if settings.default_provider_id == "demo" {
        state
            .store
            .set_default_provider(&provider.id, &provider.default_model)
            .await;
    }
    Ok(Json(provider))
}

async fn update_provider(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Json(body): Json<ProviderInput>,
) -> AppResult<Json<ProviderPublic>> {
    state
        .store
        .update_provider(&id, body)
        .await
        .map(Json)
        .ok_or_else(|| AppError::not_found("Provider not found"))
}

async fn delete_provider(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> Json<Value> {
    Json(json!({ "ok": state.store.delete_provider(&id).await }))
}

async fn test_provider(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Json(body): Json<TestRequest>,
) -> AppResult<Json<Value>> {
    let provider = state
        .store
        .get_provider(&id)
        .await
        .ok_or_else(|| AppError::not_found("Provider not found"))?;
    let model = body
        .model
        .filter(|m| !m.is_empty())
        .unwrap_or_else(|| provider.default_model.clone());
    let (adapter, _) = state.adapter_for(&id).await?;
    let (message, latency_ms) = adapter.test(&model).await?;
    Ok(Json(json!({
        "ok": true,
        "message": message,
        "latencyMs": latency_ms,
        "model": model,
    })))
}

async fn provider_models(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> AppResult<Json<Value>> {
    let (adapter, _) = state.adapter_for(&id).await?;
    let models = adapter.list_models().await?;
    state.store.set_provider_models(&id, models.clone()).await;
    Ok(Json(json!({ "models": models })))
}

async fn list_skills(State(state): State<AppState>) -> Json<Vec<Skill>> {
    Json(get_skills(&state.store).await)
}

async fn create_skill(
    State(state): State<AppState>,
    Json(body): Json<Value>,
) -> AppResult<Json<Skill>> {
    let skill = sanitize_skill(&body).map_err(AppError::bad_request)?;
    let existing = get_skills(&state.store).await;
    if existing.iter().any(|s| s.name == skill.name) {
        return Err(AppError::bad_request("A skill with that name already exists"));
    }
    Ok(Json(state.store.add_custom_skill(skill).await))
}

async fn update_skill(
    State(state): State<AppState>,
    Path(name): Path<String>,
    Json(body): Json<Value>,
) -> AppResult<Json<Value>> {
    let skills = get_skills(&state.store).await;
    let Some(existing) = skills.into_iter().find(|s| s.name == name) else {
        return Err(AppError::not_found("Skill not found"));
    };
    let is_toggle_only = body.get("enabled").is_some()
        && body.get("instructions").is_none()
        && body.get("name").is_none();
    if let Some(enabled) = body.get("enabled").and_then(|v| v.as_bool()) {
        state.store.set_skill_enabled(&name, enabled).await;
        if existing.builtin || is_toggle_only {
            return Ok(Json(json!({ "ok": true, "enabled": enabled })));
        }
    }
    if existing.builtin {
        return Ok(Json(json!({ "ok": true })));
    }
    let skill = sanitize_skill(&body).map_err(AppError::bad_request)?;
    let updated = state.store.update_custom_skill(&name, skill).await;
    Ok(Json(json!({ "ok": updated.is_some() })))
}

async fn delete_skill(
    State(state): State<AppState>,
    Path(name): Path<String>,
) -> AppResult<Json<Value>> {
    let skills = get_skills(&state.store).await;
    if skills
        .iter()
        .find(|s| s.name == name)
        .map(|s| s.builtin)
        .unwrap_or(false)
    {
        return Err(AppError::bad_request("Built-in skills cannot be deleted"));
    }
    Ok(Json(json!({ "ok": state.store.delete_custom_skill(&name).await })))
}

async fn update_settings(
    State(state): State<AppState>,
    Json(body): Json<Value>,
) -> Json<Settings> {
    Json(state.store.update_settings(body).await)
}

async fn list_projects(State(state): State<AppState>) -> Json<Vec<Project>> {
    Json(state.store.projects().await)
}

async fn create_project(
    State(state): State<AppState>,
    Json(body): Json<Value>,
) -> AppResult<Json<Project>> {
    let name = body
        .get("name")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .trim()
        .to_string();
    if name.is_empty() {
        return Err(AppError::bad_request("Project name is required"));
    }
    let emoji = body
        .get("emoji")
        .and_then(|v| v.as_str())
        .unwrap_or("📁")
        .chars()
        .take(4)
        .collect::<String>();
    let instructions = body
        .get("instructions")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .to_string();
    Ok(Json(state.store.add_project(name, emoji, instructions).await))
}

async fn update_project(
    State(state): State<AppState>,
    Path(id): Path<String>,
    Json(body): Json<Value>,
) -> AppResult<Json<Project>> {
    let project = state
        .store
        .update_project(
            &id,
            body.get("name").and_then(|v| v.as_str()).map(str::to_string),
            body.get("emoji").and_then(|v| v.as_str()).map(str::to_string),
            body.get("instructions")
                .and_then(|v| v.as_str())
                .map(str::to_string),
        )
        .await
        .ok_or_else(|| AppError::not_found("Project not found"))?;
    Ok(Json(project))
}

async fn delete_project(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> Json<Value> {
    Json(json!({ "ok": state.store.delete_project(&id).await }))
}

async fn list_artifacts(State(state): State<AppState>) -> Json<Vec<Artifact>> {
    Json(state.store.artifacts().await)
}

async fn delete_artifact(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> Json<Value> {
    Json(json!({ "ok": state.store.delete_artifact(&id).await }))
}

async fn list_memories(State(state): State<AppState>) -> Json<Vec<Memory>> {
    Json(state.store.memories().await)
}

async fn create_memory(
    State(state): State<AppState>,
    Json(body): Json<Value>,
) -> AppResult<Json<Memory>> {
    let text = body
        .get("text")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .trim();
    if text.is_empty() {
        return Err(AppError::bad_request("Memory text is required"));
    }
    Ok(Json(state.store.add_memory(text.to_string()).await))
}

async fn delete_memory(
    State(state): State<AppState>,
    Path(id): Path<String>,
) -> Json<Value> {
    Json(json!({ "ok": state.store.delete_memory(&id).await }))
}

async fn upload_file(
    State(_state): State<AppState>,
    mut multipart: Multipart,
) -> AppResult<Json<Attachment>> {
    while let Some(field) = multipart
        .next_field()
        .await
        .map_err(|e| AppError::bad_request(format!("Upload failed: {e}")))?
    {
        if field.name() != Some("file") {
            continue;
        }
        let original_name = field
            .file_name()
            .map(str::to_string)
            .unwrap_or_else(|| "upload".into());
        let mime = field
            .content_type()
            .map(str::to_string)
            .unwrap_or_else(|| mime_guess::from_path(&original_name).first_or_octet_stream().to_string());
        let is_image = is_image_mime(&mime);
        let is_text = is_text_mime(&mime);
        if !is_image && !is_text {
            return Err(AppError::bad_request(
                "Only images, text, Markdown, JSON and CSV files are supported",
            ));
        }
        let bytes: Bytes = field
            .bytes()
            .await
            .map_err(|e| AppError::bad_request(format!("Upload failed: {e}")))?;
        if bytes.len() > 12 * 1024 * 1024 {
            return Err(AppError::bad_request("File is larger than 12 MB"));
        }
        let id = format!("{}.{}", new_id(), file_ext(&mime, &original_name));
        let path = config().upload_dir.join(&id);
        tokio::fs::write(&path, &bytes).await?;
        let text = if is_text {
            Some(truncate_chars(&String::from_utf8_lossy(&bytes), 40_000))
        } else {
            None
        };
        return Ok(Json(Attachment {
            id: id.clone(),
            name: original_name,
            mime: mime.clone(),
            size: bytes.len() as u64,
            url: format!("/uploads/{id}"),
            kind: if is_image { "image".into() } else { "text".into() },
            text,
            width: None,
            height: None,
        }));
    }
    Err(AppError::bad_request("No file field found"))
}

async fn export_data(State(state): State<AppState>) -> Json<Value> {
    Json(state.store.export_data().await)
}

async fn reset_all(State(state): State<AppState>) -> Json<Value> {
    state.store.reset_all().await;
    Json(json!({ "ok": true }))
}

async fn remove_samples(State(state): State<AppState>) -> Json<Value> {
    Json(json!({ "removed": state.store.remove_samples().await }))
}

async fn usage(State(state): State<AppState>) -> Json<Usage> {
    Json(state.store.snapshot().await.usage)
}

