mod agent;
mod config;
mod context;
mod error;
mod models;
mod providers;
mod routes;
mod secrets;
mod seed;
mod skills;
mod state;
mod store;
mod tools;
mod util;

use crate::config::config;
use crate::state::AppState;
use crate::store::Store;
use axum::Router;
use std::net::SocketAddr;
use tower_http::services::{ServeDir, ServeFile};
use tracing_subscriber::EnvFilter;

#[tokio::main]
async fn main() {
    dotenvy::dotenv().ok();
    tracing_subscriber::fmt()
        .with_env_filter(
            EnvFilter::try_from_default_env()
                .unwrap_or_else(|_| EnvFilter::new("pocket_claude_server=info,tower_http=warn")),
        )
        .compact()
        .init();

    let cfg = config();
    let store = Store::load();
    store.start_saver();
    let state = AppState::new(store.clone());

    let uploads = ServeDir::new(&cfg.upload_dir);

    let index = cfg.dist_dir.join("index.html");
    let static_files = ServeDir::new(&cfg.dist_dir).not_found_service(ServeFile::new(index));
    let app = Router::new()
        .merge(routes::router(state))
        .nest_service("/uploads", uploads)
        .fallback_service(static_files);

    let addr: SocketAddr = format!("{}:{}", cfg.host, cfg.port)
        .parse()
        .expect("valid HOST:PORT");
    let listener = tokio::net::TcpListener::bind(addr)
        .await
        .unwrap_or_else(|e| panic!("Could not bind {addr}: {e}"));

    println!();
    println!("  Pocket Claude  ·  native Rust core v{}", cfg.version);
    println!("  ─────────────────────────────────────────────");
    println!("  Local     {}", cfg.local_url());
    if let Some(lan) = cfg.lan_url() {
        println!("  Network   {lan}");
    }
    println!("  Pair code {}", cfg.pair_code);
    println!("  Data      {}", cfg.data_dir.display());
    if cfg.auth_required() {
        println!("  Access    pair once per device (non-loopback requests require a token)");
    } else {
        println!("  Access    loopback only · set HOST=0.0.0.0 for phone over Wi-Fi");
    }
    println!("  Android   adb reverse tcp:8787 tcp:8787 → http://127.0.0.1:8787");
    println!();

    let shutdown_store = store.clone();
    axum::serve(
        listener,
        app.into_make_service_with_connect_info::<SocketAddr>(),
    )
    .with_graceful_shutdown(async move {
        let _ = tokio::signal::ctrl_c().await;
        println!("\n  Saving data…");
        let _ = shutdown_store.flush().await;
    })
    .await
    .expect("server error");
}
