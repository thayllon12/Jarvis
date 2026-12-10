use axum::{Json, Router, extract::DefaultBodyLimit, http::StatusCode, response::{IntoResponse, Response}, routing::{get, post}};
use serde::{Deserialize, Serialize};
use std::env;
use tower_http::{cors::CorsLayer, trace::TraceLayer};
use tracing_subscriber::EnvFilter;

#[derive(Serialize)]
struct Health { status: &'static str, service: &'static str, version: &'static str }
#[derive(Serialize)]
struct ProviderStatus { configured: bool, provider: Option<String>, text_to_3d: bool, image_to_3d: bool, message: String }
#[derive(Deserialize)]
struct TextRequest { prompt: String }
#[derive(Serialize)]
struct ApiError { error: String }

async fn health() -> Json<Health> {
    Json(Health { status: "ok", service: "dev3d-ai-api", version: env!("CARGO_PKG_VERSION") })
}

async fn providers() -> Json<ProviderStatus> {
    let provider = env::var("DEV3D_PROVIDER").ok().filter(|s| !s.trim().is_empty());
    let endpoint = env::var("DEV3D_API_URL").ok().filter(|s| !s.trim().is_empty());
    let key = env::var("DEV3D_API_KEY").ok().filter(|s| !s.trim().is_empty());
    let configured = provider.is_some() && endpoint.is_some() && key.is_some();
    Json(ProviderStatus {
        configured, provider, text_to_3d: false, image_to_3d: false,
        message: if configured { "Credenciais detectadas; adaptador do provedor ainda não foi validado.".into() }
            else { "Nenhum provedor 3D configurado no backend.".into() },
    })
}

async fn generate_text(Json(req): Json<TextRequest>) -> Response {
    let prompt = req.prompt.trim();
    if prompt.len() < 3 || prompt.len() > 2000 {
        return (StatusCode::BAD_REQUEST, Json(ApiError {
            error: "Prompt deve ter entre 3 e 2000 caracteres.".into(),
        })).into_response();
    }
    (StatusCode::NOT_IMPLEMENTED, Json(ApiError {
        error: "Geração 3D indisponível: falta configurar e implementar um adaptador real.".into(),
    })).into_response()
}

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    tracing_subscriber::fmt()
        .with_env_filter(EnvFilter::try_from_default_env().unwrap_or_else(|_| EnvFilter::new("info")))
        .init();
    let app = Router::new()
        .route("/health", get(health))
        .route("/v1/providers", get(providers))
        .route("/v1/generate/text", post(generate_text))
        .layer(DefaultBodyLimit::max(8 * 1024 * 1024))
        .layer(CorsLayer::permissive())
        .layer(TraceLayer::new_for_http());
    let addr = env::var("DEV3D_BIND").unwrap_or_else(|_| "127.0.0.1:8787".into());
    let listener = tokio::net::TcpListener::bind(&addr).await?;
    tracing::info!("Dev3D AI API listening on {addr}");
    axum::serve(listener, app).await?;
    Ok(())
}
