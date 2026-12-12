use crate::config::config;
use crate::error::{AppError, AppResult};
use crate::models::{Bootstrap, ProviderRecord, ServerInfo, Settings};
use crate::providers::{Adapter, RuntimeProvider};
use crate::skills::get_skills;
use crate::store::Store;
use std::collections::HashMap;
use std::net::IpAddr;
use std::sync::Arc;
use std::time::Instant;
use tokio::sync::Mutex;

#[derive(Clone)]
pub struct AppState {
    pub store: Store,
    pub client: reqwest::Client,
    pub started: Instant,
    pub pair_attempts: Arc<Mutex<HashMap<IpAddr, (u32, Instant)>>>,
}

impl AppState {
    pub fn new(store: Store) -> Self {
        let client = reqwest::Client::builder()
            .timeout(std::time::Duration::from_secs(300))
            .connect_timeout(std::time::Duration::from_secs(20))
            .user_agent("PocketClaude/0.1")
            .build()
            .unwrap_or_default();
        Self {
            store,
            client,
            started: Instant::now(),
            pair_attempts: Arc::new(Mutex::new(HashMap::new())),
        }
    }

    pub async fn adapter_for(&self, provider_id: &str) -> AppResult<(Adapter, ProviderRecord)> {
        let record = self
            .store
            .get_provider(provider_id)
            .await
            .ok_or_else(|| AppError::bad_request(format!("Provider `{provider_id}` not found")))?;
        let key = self.store.provider_key(provider_id).await;
        let runtime = RuntimeProvider::from_record(&record, key);
        Ok((Adapter::new(runtime, self.client.clone()), record))
    }

    pub async fn settings(&self) -> Settings {
        self.store.settings().await
    }

    pub async fn server_info(&self) -> ServerInfo {
        let providers = self.store.providers_public().await;
        let demo_only = providers.len() == 1 && providers[0].kind == crate::models::ProviderKind::Demo;
        ServerInfo {
            version: config().version.clone(),
            lan_url: if config().host == "0.0.0.0" { config().lan_url() } else { None },
            auth_required: config().auth_required(),
            demo_only,
            uptime_seconds: self.started.elapsed().as_secs(),
        }
    }

    pub async fn bootstrap(&self) -> Bootstrap {
        let snapshot = self.store.snapshot().await;
        Bootstrap {
            settings: snapshot.settings.clone(),
            providers: self.store.providers_public().await,
            conversations: self.store.list_conversations(false).await,
            skills: get_skills(&self.store).await,
            projects: snapshot.projects.clone(),
            artifacts: snapshot.artifacts.clone(),
            memories: snapshot.memories.clone(),
            usage: snapshot.usage.clone(),
            server: self.server_info().await,
        }
    }
}

