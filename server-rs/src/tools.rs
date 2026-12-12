use crate::models::{Artifact, MessageStep, Skill};
use crate::providers::ToolDef;
use crate::skills::get_skills;
use crate::store::Store;
use crate::util::{clean_html, new_id, now_iso, truncate_chars};
use scraper::{Html, Selector};
use serde_json::{Value, json};
use std::time::Duration;
use url::Url;

pub struct ToolContext<'a> {
    pub store: &'a Store,
    pub client: &'a reqwest::Client,
    pub conversation_id: &'a str,
}

pub struct ToolOutcome {
    pub ok: bool,
    pub summary: String,
    pub detail: Option<String>,
    pub llm_content: String,
    pub step: MessageStep,
    pub artifact: Option<Artifact>,
    pub skill: Option<Skill>,
}

pub fn tool_defs() -> Vec<ToolDef> {
    vec![
        ToolDef {
            name: "use_skill".into(),
            description: "Load a specialized skill's instructions into the conversation. Call this before answering when the task matches a skill.".into(),
            parameters: json!({
                "type": "object",
                "properties": {
                    "name": { "type": "string", "description": "The skill name, e.g. chemistry, math, coding" }
                },
                "required": ["name"]
            }),
        },
        ToolDef {
            name: "calculator".into(),
            description: "Evaluate a mathematical expression exactly. Use for arithmetic, units, and checking algebra.".into(),
            parameters: json!({
                "type": "object",
                "properties": {
                    "expression": { "type": "string", "description": "Expression such as (0.0143/143.5) or sqrt(1.8e-10)" }
                },
                "required": ["expression"]
            }),
        },
        ToolDef {
            name: "current_time".into(),
            description: "Get the current UTC date and time.".into(),
            parameters: json!({ "type": "object", "properties": {} }),
        },
        ToolDef {
            name: "web_search".into(),
            description: "Search the web for current information. Returns titles, URLs, and snippets.".into(),
            parameters: json!({
                "type": "object",
                "properties": {
                    "query": { "type": "string" }
                },
                "required": ["query"]
            }),
        },
        ToolDef {
            name: "fetch_url".into(),
            description: "Fetch a public web page and return its readable text. Use after web_search to read a source.".into(),
            parameters: json!({
                "type": "object",
                "properties": {
                    "url": { "type": "string" }
                },
                "required": ["url"]
            }),
        },
        ToolDef {
            name: "remember".into(),
            description: "Save a durable fact about the user to long-term memory. Only use for facts the user explicitly wants remembered.".into(),
            parameters: json!({
                "type": "object",
                "properties": {
                    "fact": { "type": "string" }
                },
                "required": ["fact"]
            }),
        },
        ToolDef {
            name: "create_artifact".into(),
            description: "Create a rendered artifact (HTML page, code file, or document) that the user can open in the Artifacts tab.".into(),
            parameters: json!({
                "type": "object",
                "properties": {
                    "title": { "type": "string" },
                    "language": { "type": "string", "description": "html, markdown, js, ts, python, css, etc." },
                    "content": { "type": "string" }
                },
                "required": ["title", "language", "content"]
            }),
        },
    ]
}

pub async fn execute_tool(ctx: &ToolContext<'_>, name: &str, args: &Value) -> ToolOutcome {
    let step_id = new_id();
    let result = match name {
        "use_skill" => {
            let skill_name = args.get("name").and_then(|v| v.as_str()).unwrap_or("");
            let skills = get_skills(ctx.store).await;
            match skills.into_iter().find(|s| s.name == skill_name && s.enabled) {
                Some(skill) => Ok((
                    format!("Loaded the {} skill.", skill.title),
                    Some(format!("Skill: {}", skill.title)),
                    format!(
                        "The user has loaded the **{}** skill. Follow these instructions for the rest of this answer:\n\n{}",
                        skill.title, skill.instructions
                    ),
                    None,
                    Some(skill),
                )),
                None => Err(format!("No enabled skill named `{skill_name}`.")),
            }
        }
        "calculator" => {
            let expression = args
                .get("expression")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .trim();
            if expression.is_empty() {
                Err("No expression provided.".into())
            } else {
                match evaluate(expression) {
                    Ok(value) => Ok((
                        format!("Calculated: {value}"),
                        Some(expression.to_string()),
                        format!("Calculator result for `{expression}`: {value}"),
                        None,
                        None,
                    )),
                    Err(err) => Err(err),
                }
            }
        }
        "current_time" => {
            let now = now_iso();
            Ok((
                "Checked the current time.".into(),
                Some(now.clone()),
                format!("Current UTC time: {now}"),
                None,
                None,
            ))
        }
        "web_search" => {
            let query = args.get("query").and_then(|v| v.as_str()).unwrap_or("");
            match web_search(ctx.client, query).await {
                Ok(results) => Ok((
                    format!("Searched the web for “{}”.", truncate_chars(query, 60)),
                    Some(format!("{} results", results.count)),
                    results.text,
                    None,
                    None,
                )),
                Err(err) => Err(err),
            }
        }
        "fetch_url" => {
            let url = args.get("url").and_then(|v| v.as_str()).unwrap_or("");
            match fetch_url(ctx.client, url).await {
                Ok(text) => Ok((
                    format!("Read {}", truncate_chars(url, 60)),
                    Some(format!("{} chars", text.chars().count())),
                    text,
                    None,
                    None,
                )),
                Err(err) => Err(err),
            }
        }
        "remember" => {
            let fact = args.get("fact").and_then(|v| v.as_str()).unwrap_or("").trim();
            if fact.is_empty() {
                Err("No fact provided.".into())
            } else {
                let memory = ctx.store.add_memory(fact.to_string()).await;
                Ok((
                    "Saved to memory.".into(),
                    Some(memory.text.clone()),
                    format!("Saved to long-term memory: {}", memory.text),
                    None,
                    None,
                ))
            }
        }
        "create_artifact" => {
            let title = args
                .get("title")
                .and_then(|v| v.as_str())
                .unwrap_or("Artifact")
                .chars()
                .take(120)
                .collect::<String>();
            let language = args
                .get("language")
                .and_then(|v| v.as_str())
                .unwrap_or("text")
                .chars()
                .take(20)
                .collect::<String>();
            let content = args
                .get("content")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .chars()
                .take(200_000)
                .collect::<String>();
            if content.trim().is_empty() {
                Err("Artifact content is empty.".into())
            } else {
                let artifact = ctx
                    .store
                    .add_artifact(
                        Some(ctx.conversation_id.to_string()),
                        title.clone(),
                        language.clone(),
                        content,
                    )
                    .await;
                Ok((
                    format!("Created artifact: {title}"),
                    Some(format!("{language} · {} chars", artifact.content.chars().count())),
                    format!(
                        "Artifact `{}` created ({}). It is visible to the user in the Artifacts tab and as a card in the chat. Do not repeat its full contents unless asked.",
                        title, language
                    ),
                    Some(artifact),
                    None,
                ))
            }
        }
        other => Err(format!("Unknown tool `{other}`.")),
    };

    match result {
        Ok((summary, detail, llm_content, artifact, skill)) => ToolOutcome {
            ok: true,
            summary,
            detail: detail.clone(),
            llm_content,
            step: MessageStep {
                id: step_id,
                step_type: if name == "use_skill" { "skill".into() } else { "tool".into() },
                name: Some(name.into()),
                label: label_for(name, args),
                detail,
                status: "done".into(),
            },
            artifact,
            skill,
        },
        Err(message) => ToolOutcome {
            ok: false,
            summary: message.clone(),
            detail: None,
            llm_content: format!("Tool `{name}` failed: {message}"),
            step: MessageStep {
                id: step_id,
                step_type: if name == "use_skill" { "skill".into() } else { "tool".into() },
                name: Some(name.into()),
                label: label_for(name, args),
                detail: Some(message.clone()),
                status: "error".into(),
            },
            artifact: None,
            skill: None,
        },
    }
}

pub fn label_for(name: &str, args: &Value) -> String {
    match name {
        "use_skill" => {
            let skill = args.get("name").and_then(|v| v.as_str()).unwrap_or("skill");
            let title = match skill {
                "chemistry" => "Chemistry",
                "math" => "Mathematics",
                "physics" => "Physics",
                "coding" => "Coding",
                "writing" => "Writing",
                "research" => "Research",
                other => other,
            };
            format!("Used {title} skill")
        }
        "calculator" => "Calculated".into(),
        "current_time" => "Checked the time".into(),
        "web_search" => "Searched the web".into(),
        "fetch_url" => "Read a source".into(),
        "remember" => "Saved to memory".into(),
        "create_artifact" => "Created an artifact".into(),
        other => format!("Used {other}"),
    }
}

fn evaluate(expression: &str) -> Result<String, String> {
    let cleaned = expression
        .replace('×', "*")
        .replace('÷', "/")
        .replace(',', "")
        .replace('−', "-");
    let value = meval::eval_str(&cleaned).map_err(|e| format!("Could not evaluate: {e}"))?;
    if !value.is_finite() {
        return Err("Result is not a finite number.".into());
    }
    let mut out = format!("{value:.10}");
    if out.contains('.') {
        out = out.trim_end_matches('0').trim_end_matches('.').to_string();
    }
    Ok(format!("{out}  (from `{cleaned}`)"))
}

struct SearchResults {
    text: String,
    count: usize,
}

async fn web_search(client: &reqwest::Client, query: &str) -> Result<SearchResults, String> {
    if query.trim().is_empty() {
        return Err("No search query provided.".into());
    }
    let encoded: String = url::form_urlencoded::byte_serialize(query.as_bytes()).collect();
    let url = format!("https://html.duckduckgo.com/html/?q={encoded}");
    let response = client
        .get(url)
        .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 PocketClaude/0.1")
        .timeout(Duration::from_secs(20))
        .send()
        .await
        .map_err(|e| format!("Search request failed: {e}"))?;
    let html = response
        .text()
        .await
        .map_err(|e| format!("Search response failed: {e}"))?;
    let lines = {
        let doc = Html::parse_document(&html);
        let result_sel = Selector::parse(".result").map_err(|_| "Parser error".to_string())?;
        let a_sel = Selector::parse("a.result__a").map_err(|_| "Parser error".to_string())?;
        let snippet_sel =
            Selector::parse(".result__snippet").map_err(|_| "Parser error".to_string())?;

        let mut lines = vec![];
        for result in doc.select(&result_sel).take(6) {
            let Some(link) = result.select(&a_sel).next() else {
                continue;
            };
            let title = link.text().collect::<Vec<_>>().join(" ").trim().to_string();
            let href = link.value().attr("href").unwrap_or("");
            let snippet = result
                .select(&snippet_sel)
                .next()
                .map(|s| s.text().collect::<Vec<_>>().join(" ").trim().to_string())
                .unwrap_or_default();
            if title.is_empty() {
                continue;
            }
            let url = decode_ddg(href).unwrap_or_else(|| href.to_string());
            let n = lines.len() + 1;
            lines.push(format!(
                "{}. **{}**\n   {}\n   {}",
                n, title, snippet, url
            ));
        }
        lines
    };

    if lines.is_empty() {
        return wikipedia_search(client, query).await;
    }
    Ok(SearchResults {
        count: lines.len(),
        text: format!("Web results for “{query}”:\n\n{}", lines.join("\n\n")),
    })
}

async fn wikipedia_search(client: &reqwest::Client, query: &str) -> Result<SearchResults, String> {
    let encoded: String = url::form_urlencoded::byte_serialize(query.as_bytes()).collect();
    let url = format!(
        "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch={encoded}&format=json&utf8=1&srlimit=5"
    );
    let response = client
        .get(url)
        .header("User-Agent", "PocketClaude/0.1")
        .timeout(Duration::from_secs(15))
        .send()
        .await
        .map_err(|e| format!("Wikipedia request failed: {e}"))?;
    let json: Value = response
        .json()
        .await
        .map_err(|e| format!("Wikipedia response failed: {e}"))?;
    let items = json
        .get("query")
        .and_then(|q| q.get("search"))
        .and_then(|s| s.as_array())
        .cloned()
        .unwrap_or_default();
    if items.is_empty() {
        return Err("No web results found. The search provider may be rate-limiting.".into());
    }
    let mut lines = vec![];
    for item in items {
        let title = item.get("title").and_then(|v| v.as_str()).unwrap_or("");
        let snippet = item
            .get("snippet")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .replace("<span class=\"searchmatch\">", "")
            .replace("</span>", "");
        let page = format!(
            "https://en.wikipedia.org/wiki/{}",
            url::form_urlencoded::byte_serialize(title.replace(' ', "_").as_bytes()).collect::<String>()
        );
        let n = lines.len() + 1;
        lines.push(format!("{}. **{}**\n   {}\n   {}", n, title, snippet, page));
    }
    Ok(SearchResults {
        count: lines.len(),
        text: format!("Wikipedia results for “{query}”:\n\n{}", lines.join("\n\n")),
    })
}

fn decode_ddg(href: &str) -> Option<String> {
    let full = if href.starts_with("//") {
        format!("https:{href}")
    } else if href.starts_with('/') {
        format!("https://duckduckgo.com{href}")
    } else {
        href.to_string()
    };
    let url = Url::parse(&full).ok()?;
    if url.host_str()?.contains("duckduckgo.com") {
        for (k, v) in url.query_pairs() {
            if k == "uddg" {
                return Some(v.to_string());
            }
        }
    }
    Some(full)
}

async fn fetch_url(client: &reqwest::Client, raw: &str) -> Result<String, String> {
    let url = Url::parse(raw).map_err(|e| format!("Invalid URL: {e}"))?;
    if !matches!(url.scheme(), "http" | "https") {
        return Err("Only http(s) URLs are supported.".into());
    }
    let host = url.host_str().unwrap_or("");
    if is_private_host(host) {
        return Err("Refusing to fetch a private or local address.".into());
    }
    let response = client
        .get(url)
        .header("User-Agent", "Mozilla/5.0 PocketClaude/0.1")
        .timeout(Duration::from_secs(25))
        .send()
        .await
        .map_err(|e| format!("Fetch failed: {e}"))?;
    if !response.status().is_success() {
        return Err(format!("Source returned HTTP {}", response.status()));
    }
    let content_type = response
        .headers()
        .get("content-type")
        .and_then(|v| v.to_str().ok())
        .unwrap_or("")
        .to_string();
    let body = response
        .text()
        .await
        .map_err(|e| format!("Could not read source: {e}"))?;
    let text = if content_type.contains("html") {
        clean_html(&body)
    } else {
        body
    };
    if text.trim().is_empty() {
        return Err("The source had no readable text.".into());
    }
    Ok(format!(
        "Source: {raw}\n\n{}",
        truncate_chars(&text, 12_000)
    ))
}

fn is_private_host(host: &str) -> bool {
    let h = host.to_lowercase();
    if h == "localhost" || h.ends_with(".local") || h == "0.0.0.0" || h == "::1" {
        return true;
    }
    if let Ok(ip) = h.parse::<std::net::IpAddr>() {
        return match ip {
            std::net::IpAddr::V4(v4) => {
                v4.is_loopback() || v4.is_private() || v4.is_link_local() || v4.is_unspecified()
            }
            std::net::IpAddr::V6(v6) => v6.is_loopback() || v6.is_unspecified(),
        };
    }
    false
}

