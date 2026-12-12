use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use serde::{Deserialize, Serialize};
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::OnceLock;

#[derive(Debug, Serialize, Deserialize)]
struct ConfigFile {
    #[serde(rename = "accessToken")]
    access_token: String,
    #[serde(rename = "secretKey")]
    secret_key: String,
    #[serde(rename = "createdAt")]
    created_at: String,
}

#[derive(Debug)]
#[allow(dead_code)]
pub struct Config {
    pub root: PathBuf,
    pub data_dir: PathBuf,
    pub upload_dir: PathBuf,
    pub dist_dir: PathBuf,
    pub skills_dir: PathBuf,
    pub host: String,
    pub port: u16,
    pub version: String,
    pub access_token: String,
    pub secret_key: Vec<u8>,
    pub pair_code: String,
}

static CONFIG: OnceLock<Config> = OnceLock::new();

pub fn config() -> &'static Config {
    CONFIG.get_or_init(load)
}

fn load() -> Config {
    let mut root = std::env::var("POCKET_ROOT")
        .map(PathBuf::from)
        .unwrap_or_else(|_| std::env::current_dir().unwrap_or_else(|_| PathBuf::from(".")));
    if root.file_name().and_then(|n| n.to_str()) == Some("server-rs") {
        root = root.parent().unwrap_or(&root).to_path_buf();
    }
    let data_dir = std::env::var("POCKET_DATA_DIR")
        .map(PathBuf::from)
        .unwrap_or_else(|_| root.join("data"));
    let upload_dir = data_dir.join("uploads");
    fs::create_dir_all(&upload_dir).ok();

    let config_path = data_dir.join("config.json");
    let cfg = read_or_create(&config_path);
    let secret_key = URL_SAFE_NO_PAD
        .decode(&cfg.secret_key)
        .unwrap_or_else(|_| vec![0u8; 32]);

    Config {
        dist_dir: root.join("dist"),
        skills_dir: root.join("skills"),
        root,
        data_dir,
        upload_dir,
        host: std::env::var("HOST").unwrap_or_else(|_| "127.0.0.1".into()),
        port: std::env::var("PORT")
            .ok()
            .and_then(|p| p.parse().ok())
            .unwrap_or(8787),
        version: env!("CARGO_PKG_VERSION").into(),
        access_token: cfg.access_token,
        secret_key,
        pair_code: crate::util::random_code(),
    }
}

fn read_or_create(path: &Path) -> ConfigFile {
    if let Ok(raw) = fs::read_to_string(path) {
        if let Ok(cfg) = serde_json::from_str::<ConfigFile>(&raw) {
            if !cfg.access_token.is_empty() && !cfg.secret_key.is_empty() {
                return cfg;
            }
        }
    }
    let cfg = ConfigFile {
        access_token: crate::util::random_token(24),
        secret_key: crate::util::random_token(32),
        created_at: crate::util::now_iso(),
    };
    let raw = serde_json::to_string_pretty(&cfg).unwrap();
    fs::write(path, raw).ok();
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        fs::set_permissions(path, fs::Permissions::from_mode(0o600)).ok();
    }
    cfg
}

impl Config {
    pub fn auth_required(&self) -> bool {
        !(self.host == "127.0.0.1" || self.host == "localhost" || self.host == "::1")
    }

    pub fn local_url(&self) -> String {
        let host = if self.host == "0.0.0.0" {
            "127.0.0.1"
        } else {
            &self.host
        };
        format!("http://{}:{}", host, self.port)
    }

    pub fn lan_url(&self) -> Option<String> {
        crate::util::lan_url(self.port)
    }
}
