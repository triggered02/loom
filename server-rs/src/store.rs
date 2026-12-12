use crate::config::config;
use crate::models::*;
use crate::secrets::{decrypt_secret, encrypt_secret, mask_key};
use crate::models::preview;
use crate::util::{new_id, now_iso};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use tokio::sync::{Mutex, RwLock};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DbMeta {
    pub created_at: String,
    #[serde(default)]
    pub sample_seeded: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Db {
    pub version: u32,
    pub providers: Vec<ProviderRecord>,
    pub conversations: Vec<Conversation>,
    #[serde(default)]
    pub settings: Settings,
    #[serde(default)]
    pub custom_skills: Vec<Skill>,
    #[serde(default)]
    pub skill_overrides: HashMap<String, bool>,
    #[serde(default)]
    pub projects: Vec<Project>,
    #[serde(default)]
    pub artifacts: Vec<Artifact>,
    #[serde(default)]
    pub memories: Vec<Memory>,
    #[serde(default)]
    pub usage: Usage,
    pub meta: DbMeta,
}

#[derive(Debug, Clone, Default, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateConversation {
    pub title: Option<String>,
    pub provider_id: Option<String>,
    pub model: Option<String>,
    pub project_id: Option<String>,
    #[serde(default)]
    pub clear_project: bool,
    pub pinned: Option<bool>,
    pub archived: Option<bool>,
    pub summary: Option<String>,
    pub summary_through: Option<String>,
    pub compacted_at: Option<String>,
}

#[derive(Clone)]
pub struct Store {
    inner: Arc<RwLock<Db>>,
    path: PathBuf,
    dirty: Arc<AtomicBool>,
    save_lock: Arc<Mutex<()>>,
}

impl Store {
    pub fn load() -> Self {
        let path = config().data_dir.join("db.json");
        let db = match std::fs::read_to_string(&path) {
            Ok(raw) => match serde_json::from_str::<Db>(&raw) {
                Ok(mut db) if db.version == 1 => {
                    db.settings = merge_settings_defaults(&db.settings);
                    db
                }
                _ => {
                    let _ = std::fs::copy(&path, format!("{}.corrupt-{}", path.display(), crate::util::now_unix()));
                    crate::seed::seed_database(false)
                }
            },
            Err(_) => crate::seed::seed_database(false),
        };
        if !path.exists() {
            let raw = serde_json::to_string_pretty(&db).unwrap_or_default();
            std::fs::write(&path, raw).ok();
        }
        Self {
            inner: Arc::new(RwLock::new(db)),
            path,
            dirty: Arc::new(AtomicBool::new(false)),
            save_lock: Arc::new(Mutex::new(())),
        }
    }

    pub fn start_saver(&self) {
        let store = self.clone();
        tokio::spawn(async move {
            loop {
                tokio::time::sleep(std::time::Duration::from_millis(400)).await;
                if store.dirty.load(Ordering::Relaxed) {
                    let _ = store.flush().await;
                }
            }
        });
    }

    pub async fn flush(&self) -> Result<(), String> {
        let _guard = self.save_lock.lock().await;
        let snapshot = self.inner.read().await.clone();
        let raw = serde_json::to_vec_pretty(&snapshot).map_err(|e| e.to_string())?;
        let tmp = self.path.with_extension("json.tmp");
        tokio::fs::write(&tmp, raw).await.map_err(|e| e.to_string())?;
        tokio::fs::rename(&tmp, &self.path)
            .await
            .map_err(|e| e.to_string())?;
        self.dirty.store(false, Ordering::Relaxed);
        Ok(())
    }

    fn touch(&self) {
        self.dirty.store(true, Ordering::Relaxed);
    }

    pub async fn snapshot(&self) -> Db {
        self.inner.read().await.clone()
    }

    pub async fn settings(&self) -> Settings {
        self.inner.read().await.settings.clone()
    }

    pub async fn update_settings(&self, patch: Value) -> Settings {
        let mut db = self.inner.write().await;
        let mut base = serde_json::to_value(&db.settings).unwrap_or(Value::Object(Default::default()));
        if let (Some(base_obj), Some(patch_obj)) = (base.as_object_mut(), patch.as_object()) {
            for (k, v) in patch_obj {
                base_obj.insert(k.clone(), v.clone());
            }
        }
        if let Ok(settings) = serde_json::from_value::<Settings>(base) {
            db.settings = settings;
            let out = db.settings.clone();
            drop(db);
            self.touch();
            out
        } else {
            db.settings.clone()
        }
    }

    pub async fn list_conversations(&self, include_archived: bool) -> Vec<ConversationSummary> {
        let db = self.inner.read().await;
        let mut items: Vec<ConversationSummary> = db
            .conversations
            .iter()
            .filter(|c| include_archived || !c.archived)
            .map(summary_of)
            .collect();
        items.sort_by(|a, b| {
            b.pinned
                .cmp(&a.pinned)
                .then_with(|| b.updated_at.cmp(&a.updated_at))
        });
        items
    }

    pub async fn get_conversation(&self, id: &str) -> Option<Conversation> {
        self.inner
            .read()
            .await
            .conversations
            .iter()
            .find(|c| c.id == id)
            .cloned()
    }

    pub async fn create_conversation(
        &self,
        title: Option<String>,
        provider_id: Option<String>,
        model: Option<String>,
        project_id: Option<String>,
        is_sample: bool,
    ) -> Conversation {
        let mut db = self.inner.write().await;
        let ts = now_iso();
        let provider_id = provider_id.unwrap_or_else(|| db.settings.default_provider_id.clone());
        let provider = db.providers.iter().find(|p| p.id == provider_id);
        let model = model
            .or_else(|| provider.map(|p| p.default_model.clone()))
            .unwrap_or_else(|| db.settings.default_model.clone());
        let conversation = Conversation {
            id: new_id(),
            title: title.unwrap_or_else(|| "New chat".into()),
            provider_id,
            model,
            project_id,
            pinned: false,
            archived: false,
            created_at: ts.clone(),
            updated_at: ts,
            message_count: 0,
            last_message_preview: None,
            is_sample: if is_sample { Some(true) } else { None },
            messages: vec![],
            summary: None,
            summary_through: None,
            compacted_at: None,
        };
        db.conversations.push(conversation.clone());
        drop(db);
        self.touch();
        conversation
    }

    pub async fn update_conversation(
        &self,
        id: &str,
        patch: UpdateConversation,
    ) -> Option<Conversation> {
        let mut db = self.inner.write().await;
        let c = db.conversations.iter_mut().find(|c| c.id == id)?;
        if let Some(v) = patch.title {
            c.title = v;
        }
        if let Some(v) = patch.provider_id {
            c.provider_id = v;
        }
        if let Some(v) = patch.model {
            c.model = v;
        }
        if patch.clear_project {
            c.project_id = None;
        } else if let Some(v) = patch.project_id {
            c.project_id = Some(v);
        }
        if let Some(v) = patch.pinned {
            c.pinned = v;
        }
        if let Some(v) = patch.archived {
            c.archived = v;
        }
        if let Some(v) = patch.summary {
            c.summary = Some(v);
        }
        if let Some(v) = patch.summary_through {
            c.summary_through = Some(v);
        }
        if let Some(v) = patch.compacted_at {
            c.compacted_at = Some(v);
        }
        c.updated_at = now_iso();
        let out = c.clone();
        drop(db);
        self.touch();
        Some(out)
    }

    pub async fn delete_conversation(&self, id: &str) -> bool {
        let mut db = self.inner.write().await;
        let before = db.conversations.len();
        db.conversations.retain(|c| c.id != id);
        for artifact in db.artifacts.iter_mut() {
            if artifact.conversation_id.as_deref() == Some(id) {
                artifact.conversation_id = None;
            }
        }
        let changed = before != db.conversations.len();
        drop(db);
        if changed {
            self.touch();
        }
        changed
    }

    pub async fn add_message(&self, conversation_id: &str, message: ChatMessage) -> Option<Conversation> {
        let mut db = self.inner.write().await;
        let c = db.conversations.iter_mut().find(|c| c.id == conversation_id)?;
        if c.title == "New chat" && message.role == "user" {
            c.title = fallback_title(&message.content);
        }
        c.messages.push(message.clone());
        c.message_count = c.messages.len();
        c.updated_at = message.created_at.clone();
        let out = c.clone();
        drop(db);
        self.touch();
        Some(out)
    }



    pub async fn remove_last_assistant(&self, conversation_id: &str) -> Option<ChatMessage> {
        let mut db = self.inner.write().await;
        let c = db.conversations.iter_mut().find(|c| c.id == conversation_id)?;
        let idx = c.messages.iter().rposition(|m| m.role == "assistant")?;
        let removed = c.messages.remove(idx);
        c.message_count = c.messages.len();
        c.updated_at = now_iso();
        drop(db);
        self.touch();
        Some(removed)
    }

    pub async fn providers_public(&self) -> Vec<ProviderPublic> {
        let db = self.inner.read().await;
        db.providers.iter().map(public_provider).collect()
    }

    pub async fn get_provider(&self, id: &str) -> Option<ProviderRecord> {
        self.inner
            .read()
            .await
            .providers
            .iter()
            .find(|p| p.id == id)
            .cloned()
    }

    pub async fn provider_key(&self, id: &str) -> String {
        self.get_provider(id)
            .await
            .map(|p| decrypt_secret(&p.api_key_enc))
            .unwrap_or_default()
    }

    pub async fn add_provider(&self, input: ProviderInput) -> ProviderPublic {
        let mut db = self.inner.write().await;
        let ts = now_iso();
        let default_model = input
            .default_model
            .clone()
            .or_else(|| input.models.first().cloned())
            .unwrap_or_default();
        let record = ProviderRecord {
            id: new_id(),
            name: input.name.trim().to_string(),
            kind: input.kind,
            base_url: input.base_url.trim().trim_end_matches('/').to_string(),
            api_key_enc: input
                .api_key
                .as_deref()
                .filter(|k| !k.is_empty())
                .map(encrypt_secret)
                .unwrap_or_default(),
            models: input.models,
            default_model,
            headers: input.headers,
            created_at: ts.clone(),
            updated_at: ts,
            builtin: false,
        };
        db.providers.push(record.clone());
        let out = public_provider(&record);
        drop(db);
        self.touch();
        out
    }

    pub async fn update_provider(
        &self,
        id: &str,
        input: ProviderInput,
    ) -> Option<ProviderPublic> {
        let mut db = self.inner.write().await;
        let p = db.providers.iter_mut().find(|p| p.id == id)?;
        p.name = input.name.trim().to_string();
        p.kind = input.kind;
        p.base_url = input.base_url.trim().trim_end_matches('/').to_string();
        if let Some(key) = input.api_key {
            p.api_key_enc = if key.is_empty() {
                String::new()
            } else {
                encrypt_secret(&key)
            };
        }
        if !input.models.is_empty() {
            p.models = input.models;
        }
        if let Some(model) = input.default_model {
            p.default_model = model;
        }
        if !input.headers.is_empty() {
            p.headers = input.headers;
        }
        p.updated_at = now_iso();
        let out = public_provider(p);
        drop(db);
        self.touch();
        Some(out)
    }

    pub async fn delete_provider(&self, id: &str) -> bool {
        let mut db = self.inner.write().await;
        let before = db.providers.len();
        db.providers.retain(|p| p.id != id);
        if db.settings.default_provider_id == id {
            if let Some((first_id, first_model)) = db
                .providers
                .first()
                .map(|p| (p.id.clone(), p.default_model.clone()))
            {
                db.settings.default_provider_id = first_id;
                db.settings.default_model = first_model;
            }
        }
        let changed = before != db.providers.len();
        drop(db);
        if changed {
            self.touch();
        }
        changed
    }

    pub async fn set_provider_models(&self, id: &str, models: Vec<String>) {
        let mut db = self.inner.write().await;
        if let Some(p) = db.providers.iter_mut().find(|p| p.id == id) {
            if p.default_model.is_empty() {
                p.default_model = models.first().cloned().unwrap_or_default();
            }
            p.models = models;
            p.updated_at = now_iso();
        }
        drop(db);
        self.touch();
    }

    pub async fn set_default_provider(&self, id: &str, model: &str) {
        let mut db = self.inner.write().await;
        db.settings.default_provider_id = id.to_string();
        db.settings.default_model = model.to_string();
        drop(db);
        self.touch();
    }

    pub async fn custom_skills(&self) -> Vec<Skill> {
        self.inner.read().await.custom_skills.clone()
    }

    pub async fn skill_overrides(&self) -> HashMap<String, bool> {
        self.inner.read().await.skill_overrides.clone()
    }

    pub async fn set_skill_enabled(&self, name: &str, enabled: bool) {
        let mut db = self.inner.write().await;
        db.skill_overrides.insert(name.to_string(), enabled);
        drop(db);
        self.touch();
    }

    pub async fn add_custom_skill(&self, skill: Skill) -> Skill {
        let mut db = self.inner.write().await;
        db.custom_skills.push(skill.clone());
        drop(db);
        self.touch();
        skill
    }

    pub async fn update_custom_skill(&self, name: &str, skill: Skill) -> Option<Skill> {
        let mut db = self.inner.write().await;
        let existing = db.custom_skills.iter_mut().find(|s| s.name == name)?;
        *existing = skill.clone();
        drop(db);
        self.touch();
        Some(skill)
    }

    pub async fn delete_custom_skill(&self, name: &str) -> bool {
        let mut db = self.inner.write().await;
        let before = db.custom_skills.len();
        db.custom_skills.retain(|s| s.name != name);
        let changed = before != db.custom_skills.len();
        drop(db);
        if changed {
            self.touch();
        }
        changed
    }

    pub async fn projects(&self) -> Vec<Project> {
        self.inner.read().await.projects.clone()
    }

    pub async fn add_project(&self, name: String, emoji: String, instructions: String) -> Project {
        let mut db = self.inner.write().await;
        let ts = now_iso();
        let project = Project {
            id: new_id(),
            name,
            emoji,
            instructions,
            created_at: ts.clone(),
            updated_at: ts,
        };
        db.projects.push(project.clone());
        drop(db);
        self.touch();
        project
    }

    pub async fn update_project(
        &self,
        id: &str,
        name: Option<String>,
        emoji: Option<String>,
        instructions: Option<String>,
    ) -> Option<Project> {
        let mut db = self.inner.write().await;
        let p = db.projects.iter_mut().find(|p| p.id == id)?;
        if let Some(v) = name {
            p.name = v;
        }
        if let Some(v) = emoji {
            p.emoji = v;
        }
        if let Some(v) = instructions {
            p.instructions = v;
        }
        p.updated_at = now_iso();
        let out = p.clone();
        drop(db);
        self.touch();
        Some(out)
    }

    pub async fn delete_project(&self, id: &str) -> bool {
        let mut db = self.inner.write().await;
        let before = db.projects.len();
        db.projects.retain(|p| p.id != id);
        for c in db.conversations.iter_mut() {
            if c.project_id.as_deref() == Some(id) {
                c.project_id = None;
            }
        }
        let changed = before != db.projects.len();
        drop(db);
        if changed {
            self.touch();
        }
        changed
    }

    pub async fn artifacts(&self) -> Vec<Artifact> {
        let mut items = self.inner.read().await.artifacts.clone();
        items.sort_by(|a, b| b.created_at.cmp(&a.created_at));
        items
    }

    pub async fn add_artifact(
        &self,
        conversation_id: Option<String>,
        title: String,
        language: String,
        content: String,
    ) -> Artifact {
        let mut db = self.inner.write().await;
        let artifact = Artifact {
            id: new_id(),
            conversation_id,
            title,
            language,
            content,
            created_at: now_iso(),
        };
        db.artifacts.push(artifact.clone());
        drop(db);
        self.touch();
        artifact
    }

    pub async fn delete_artifact(&self, id: &str) -> bool {
        let mut db = self.inner.write().await;
        let before = db.artifacts.len();
        db.artifacts.retain(|a| a.id != id);
        let changed = before != db.artifacts.len();
        drop(db);
        if changed {
            self.touch();
        }
        changed
    }

    pub async fn memories(&self) -> Vec<Memory> {
        self.inner.read().await.memories.clone()
    }

    pub async fn add_memory(&self, text: String) -> Memory {
        let mut db = self.inner.write().await;
        let memory = Memory {
            id: new_id(),
            text: text.trim().to_string(),
            created_at: now_iso(),
        };
        db.memories.push(memory.clone());
        drop(db);
        self.touch();
        memory
    }

    pub async fn delete_memory(&self, id: &str) -> bool {
        let mut db = self.inner.write().await;
        let before = db.memories.len();
        db.memories.retain(|m| m.id != id);
        let changed = before != db.memories.len();
        drop(db);
        if changed {
            self.touch();
        }
        changed
    }

    pub async fn record_usage(&self, input: Option<u64>, output: Option<u64>) {
        let mut db = self.inner.write().await;
        db.usage.requests += 1;
        db.usage.input_tokens += input.unwrap_or(0);
        db.usage.output_tokens += output.unwrap_or(0);
        drop(db);
        self.touch();
    }

    pub async fn search(&self, query: &str) -> Vec<SearchHit> {
        let q = query.trim().to_lowercase();
        if q.is_empty() {
            return vec![];
        }
        let db = self.inner.read().await;
        let mut hits = vec![];
        for c in &db.conversations {
            if c.archived {
                continue;
            }
            if c.title.to_lowercase().contains(&q) {
                hits.push(SearchHit {
                    conversation_id: c.id.clone(),
                    title: c.title.clone(),
                    snippet: c.title.clone(),
                    role: "title".into(),
                    updated_at: c.updated_at.clone(),
                });
            }
            for m in &c.messages {
                if let Some(snippet) = snippet_around(&m.content, &q) {
                    hits.push(SearchHit {
                        conversation_id: c.id.clone(),
                        title: c.title.clone(),
                        snippet,
                        role: m.role.clone(),
                        updated_at: c.updated_at.clone(),
                    });
                }
            }
        }
        hits.truncate(40);
        hits
    }

    pub async fn remove_samples(&self) -> usize {
        let mut db = self.inner.write().await;
        let before = db.conversations.len();
        db.conversations.retain(|c| c.is_sample != Some(true));
        let removed = before - db.conversations.len();
        drop(db);
        if removed > 0 {
            self.touch();
        }
        removed
    }

    pub async fn export_data(&self) -> Value {
        let db = self.inner.read().await;
        let providers: Vec<Value> = db
            .providers
            .iter()
            .map(|p| {
                let mut v = serde_json::to_value(public_provider(p)).unwrap_or(Value::Null);
                if let Some(obj) = v.as_object_mut() {
                    obj.remove("apiKeyEnc");
                }
                v
            })
            .collect();
        serde_json::json!({
            "exportedAt": now_iso(),
            "app": "pocket-claude",
            "version": 1,
            "settings": db.settings,
            "conversations": db.conversations,
            "providers": providers,
            "customSkills": db.custom_skills,
            "projects": db.projects,
            "artifacts": db.artifacts,
            "memories": db.memories,
        })
    }

    pub async fn reset_all(&self) {
        let fresh = crate::seed::seed_database(true);
        let mut db = self.inner.write().await;
        *db = fresh;
        drop(db);
        self.touch();
        let _ = self.flush().await;
    }
}

fn merge_settings_defaults(s: &Settings) -> Settings {
    let mut base = serde_json::to_value(Settings::default()).unwrap();
    if let (Some(base_obj), Ok(Value::Object(actual))) = (base.as_object_mut(), serde_json::to_value(s)) {
        for (k, v) in actual {
            base_obj.insert(k, v);
        }
    }
    serde_json::from_value(base).unwrap_or_default()
}

fn public_provider(p: &ProviderRecord) -> ProviderPublic {
    let key = decrypt_secret(&p.api_key_enc);
    ProviderPublic {
        id: p.id.clone(),
        name: p.name.clone(),
        kind: p.kind.clone(),
        base_url: p.base_url.clone(),
        models: p.models.clone(),
        default_model: p.default_model.clone(),
        has_key: !key.is_empty(),
        key_hint: mask_key(&key),
        headers: p.headers.clone(),
        created_at: p.created_at.clone(),
        updated_at: p.updated_at.clone(),
        builtin: p.builtin,
    }
}

pub fn summary_of(c: &Conversation) -> ConversationSummary {
    ConversationSummary {
        id: c.id.clone(),
        title: c.title.clone(),
        provider_id: c.provider_id.clone(),
        model: c.model.clone(),
        project_id: c.project_id.clone(),
        pinned: c.pinned,
        archived: c.archived,
        created_at: c.created_at.clone(),
        updated_at: c.updated_at.clone(),
        message_count: c.messages.len(),
        last_message_preview: c.messages.last().map(|m| preview(&m.content)),
        is_sample: c.is_sample,
    }
}

fn snippet_around(text: &str, q: &str) -> Option<String> {
    let lower = text.to_lowercase();
    let byte_idx = lower.find(q)?;
    let char_idx = lower[..byte_idx].chars().count();
    let chars: Vec<char> = text.chars().collect();
    let q_chars = q.chars().count();
    let start = char_idx.saturating_sub(55);
    let end = (char_idx + q_chars + 85).min(chars.len());
    let mut out = String::new();
    if start > 0 {
        out.push('…');
    }
    out.extend(chars[start..end].iter());
    if end < chars.len() {
        out.push('…');
    }
    Some(out.split_whitespace().collect::<Vec<_>>().join(" "))
}
