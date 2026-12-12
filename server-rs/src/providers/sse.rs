use crate::error::{AppError, AppResult};
use futures_util::StreamExt;
use futures_util::stream::BoxStream;

#[derive(Debug, Clone)]
pub struct SSEFrame {
    pub event: Option<String>,
    pub data: String,
}

pub fn sse_frames(response: reqwest::Response) -> BoxStream<'static, AppResult<SSEFrame>> {
    Box::pin(async_stream::try_stream! {
        let mut stream = response.bytes_stream();
        let mut buffer = String::new();
        while let Some(chunk) = stream.next().await {
            let chunk = chunk.map_err(|e| AppError::new(
                axum::http::StatusCode::BAD_GATEWAY,
                format!("Stream read failed: {e}"),
            ))?;
            buffer.push_str(&String::from_utf8_lossy(&chunk));
            for frame in extract(&mut buffer, false) {
                yield frame;
            }
        }
        for frame in extract(&mut buffer, true) {
            yield frame;
        }
    })
}

fn extract(buffer: &mut String, flush: bool) -> Vec<SSEFrame> {
    let normalized = buffer.replace("\r\n", "\n");
    *buffer = normalized;
    let mut frames = vec![];
    loop {
        let Some(idx) = buffer.find("\n\n") else {
            break;
        };
        let block = buffer[..idx].to_string();
        buffer.drain(..idx + 2);
        if let Some(frame) = parse_block(&block) {
            frames.push(frame);
        }
    }
    if flush && !buffer.trim().is_empty() {
        if let Some(frame) = parse_block(buffer) {
            frames.push(frame);
        }
        buffer.clear();
    }
    frames
}

fn parse_block(block: &str) -> Option<SSEFrame> {
    let mut event = None;
    let mut data = vec![];
    for line in block.lines() {
        if line.starts_with(':') {
            continue;
        }
        if let Some(rest) = line.strip_prefix("event:") {
            event = Some(rest.trim().to_string());
        } else if let Some(rest) = line.strip_prefix("data:") {
            data.push(rest.strip_prefix(' ').unwrap_or(rest).to_string());
        }
    }
    if data.is_empty() {
        None
    } else {
        Some(SSEFrame {
            event,
            data: data.join("\n"),
        })
    }
}
