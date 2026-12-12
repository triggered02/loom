use super::{LLMMessage, ProviderEvent, StreamOptions};
use crate::error::AppResult;
use futures_util::stream::BoxStream;
use serde_json::json;
use std::time::Duration;

pub struct DemoAdapter;

impl DemoAdapter {
    pub fn new() -> Self {
        Self
    }

    pub fn stream(&self, opts: StreamOptions) -> BoxStream<'static, AppResult<ProviderEvent>> {
        Box::pin(async_stream::try_stream! {
            let fast = std::env::var("DEMO_FAST").ok().as_deref() == Some("1");
            let system = opts
                .messages
                .iter()
                .filter(|m| m.role == "system")
                .map(|m| m.content.clone())
                .collect::<Vec<_>>()
                .join("\n");

            if system.to_lowercase().contains("title generator")
                || system.to_lowercase().contains("conversation title")
            {
                let prompt = opts.messages.iter().rev().find(|m| m.role == "user").map(|m| m.content.clone()).unwrap_or_default();
                let title = crate::models::fallback_title(prompt.split("User:").last().unwrap_or(&prompt));
                yield ProviderEvent::Text(title.trim_end_matches(|c: char| matches!(c, ':' | '.')).to_string());
                return;
            }
            if system.to_lowercase().contains("summarize") {
                let prompt = opts.messages.iter().rev().find(|m| m.role == "user").map(|m| m.content.clone()).unwrap_or_default();
                let summary = summarize(&prompt);
                yield ProviderEvent::Text(summary);
                return;
            }

            let last_user_idx = opts.messages.iter().rposition(|m| m.role == "user");
            let user_text = last_user_idx
                .and_then(|i| opts.messages.get(i))
                .map(|m| m.content.clone())
                .unwrap_or_default();
            let last_tool = last_user_idx
                .map(|i| opts.messages[i + 1..].iter().rev().find(|m| m.role == "tool").cloned())
                .flatten();

            let has_tool = |name: &str| opts.tools.iter().any(|t| t.name == name);

            if last_tool.is_none() {
                if let Some((skill, title)) = detect_skill(&user_text) {
                    if has_tool("use_skill") {
                        yield ProviderEvent::Thinking(format!("This looks like a {title} question. Loading the skill first."));
                        if !fast { tokio::time::sleep(Duration::from_millis(180)).await; }
                        yield ProviderEvent::ToolCall {
                            id: format!("demo_skill_{}", crate::util::now_unix()),
                            name: "use_skill".into(),
                            args: json!({ "name": skill }),
                        };
                        return;
                    }
                }
                if has_tool("calculator") {
                    if let Some(expr) = extract_expression(&user_text) {
                        yield ProviderEvent::Thinking("I should evaluate that numerically instead of guessing.".into());
                        yield ProviderEvent::ToolCall {
                            id: format!("demo_calc_{}", crate::util::now_unix()),
                            name: "calculator".into(),
                            args: json!({ "expression": expr }),
                        };
                        return;
                    }
                }
                if has_tool("create_artifact") && wants_artifact(&user_text) {
                    yield ProviderEvent::Thinking("A live artifact will be more useful than a wall of text here.".into());
                    let title = "Demo artifact";
                    let content = artifact_html(title, &user_text);
                    yield ProviderEvent::ToolCall {
                        id: format!("demo_artifact_{}", crate::util::now_unix()),
                        name: "create_artifact".into(),
                        args: json!({ "title": title, "language": "html", "content": content }),
                    };
                    return;
                }
                if has_tool("web_search") && wants_search(&user_text) {
                    yield ProviderEvent::Thinking("This is time-sensitive, so I should check the web.".into());
                    yield ProviderEvent::ToolCall {
                        id: format!("demo_search_{}", crate::util::now_unix()),
                        name: "web_search".into(),
                        args: json!({ "query": user_text.chars().take(140).collect::<String>() }),
                    };
                    return;
                }
            }

            let tool_name = last_tool.as_ref().and_then(|t| t.tool_name.clone()).unwrap_or_default();
            let tool_content = last_tool.as_ref().map(|t| t.content.clone()).unwrap_or_default();
            let answer = if tool_name == "calculator" {
                format!("The calculator returned:\n\n```\n{}\n```\n\nThat is the exact evaluated value.", tool_content.trim())
            } else if tool_name == "create_artifact" {
                "Done — I built a live artifact. Open it from the **Artifacts** tab (or the card above) to see the rendered page. The source is editable there too.".to_string()
            } else if tool_name == "web_search" {
                format!("Here is what I found:\n\n{}\n\n_Demo model: results come from the live search tool, but the summary is local._", tool_content.trim())
            } else if tool_name == "use_skill" {
                answer_for_skill(&user_text, &tool_content)
            } else {
                answer_for_skill(&user_text, "")
            };

            let thinking = if tool_name == "use_skill" {
                Some("Working through the problem with the loaded skill's checklist.".to_string())
            } else {
                None
            };
            if let Some(thinking) = thinking {
                yield ProviderEvent::Thinking(thinking);
            }
            let chunks = chunk_words(&answer);
            let input = (opts.messages.iter().map(|m| m.content.chars().count()).sum::<usize>() / 4).max(1) as u64;
            yield ProviderEvent::Usage { input: Some(input), output: Some((answer.chars().count() / 4).max(1) as u64) };
            for chunk in chunks {
                yield ProviderEvent::Text(chunk);
                if !fast { tokio::time::sleep(Duration::from_millis(9)).await; }
            }
        })
    }
}

fn detect_skill(text: &str) -> Option<(&'static str, &'static str)> {
    let t = text.to_lowercase();
    let checks: [(&str, &str, &[&str]); 6] = [
        ("chemistry", "Chemistry", &["chemistry", "reaction", "equilibrium", "ksp", "pka", "buffer", "molar", "titration", "molecule", "agcl", "ph "]),
        ("math", "Mathematics", &["math", "integral", "derivative", "solve for", "equation", "matrix", "probability", "∫", "sqrt"]),
        ("physics", "Physics", &["physics", "velocity", "force", "newton", "gradient", "pressure", "circuit", "thermodynamic"]),
        ("coding", "Coding", &["code", "typescript", "javascript", "python", "react", "bug", "api", "sql", "function"]),
        ("writing", "Writing", &["rewrite", "proofread", "draft", "email", "essay", "grammar", "tone"]),
        ("research", "Research", &["research", "latest", "news", "compare", "source", "who is", "what happened"]),
    ];
    for (name, title, words) in checks {
        if words.iter().any(|w| t.contains(w)) {
            return Some((name, title));
        }
    }
    None
}

fn extract_expression(text: &str) -> Option<String> {
    let lower = text.to_lowercase();
    if !(lower.contains("calculate")
        || lower.contains("compute")
        || lower.contains("evaluate")
        || lower.contains("what is"))
    {
        return None;
    }
    let allowed = |c: char| c.is_ascii_digit() || "+-*/^().% ".contains(c);
    let mut best = String::new();
    let mut current = String::new();
    for c in text.chars() {
        if allowed(c) {
            current.push(c);
        } else {
            if current.trim().len() > best.trim().len() {
                best = current.clone();
            }
            current.clear();
        }
    }
    if current.trim().len() > best.trim().len() {
        best = current;
    }
    let candidate = best.trim().to_string();
    if candidate.len() >= 3
        && candidate.chars().any(|c| c.is_ascii_digit())
        && candidate.chars().any(|c| "+-*/^".contains(c))
    {
        Some(candidate)
    } else {
        None
    }
}

fn wants_artifact(text: &str) -> bool {
    let t = text.to_lowercase();
    ["artifact", "landing page", "html page", "build me a", "make a website", "interactive demo"]
        .iter()
        .any(|w| t.contains(w))
}

fn wants_search(text: &str) -> bool {
    let t = text.to_lowercase();
    ["search", "latest", "news", "current price", "who won", "what happened"]
        .iter()
        .any(|w| t.contains(w))
}

fn answer_for_skill(text: &str, skill: &str) -> String {
    let t = text.to_lowercase();
    let chemistry = skill.to_lowercase().contains("chemistry") || t.contains("agcl") || t.contains("pka") || t.contains("buffer");
    let math = skill.to_lowercase().contains("math") || t.contains("integral") || t.contains("∫");
    if chemistry {
        if t.contains("agcl") || t.contains("ksp") {
            return r#"Common-ion effect, without the hand-waving:

$$K_{sp}=[\mathrm{Ag^+}][\mathrm{Cl^-}]=1.8\times10^{-10}$$

In 0.10 M NaCl, chloride is already ~0.10 M. The amount that dissolves is tiny, so:

$$[\mathrm{Ag^+}]=\frac{K_{sp}}{0.10}=1.8\times10^{-9}\ \mathrm{M}$$

In pure water, $s=\sqrt{K_{sp}}=1.3\times10^{-5}\ \mathrm{M}$ — roughly **7,000× larger**.

The extra $\mathrm{Cl^-}$ pushes the dissolution equilibrium left. That is the common-ion effect; $K_{sp}$ is enough to calculate it."#.to_string();
        }
        return r#"Let's set it up properly.

1. **Write the balanced equation** and the equilibrium expression.
2. **List the initial and equilibrium concentrations** in a table.
3. **Substitute into $K$**, state any approximation, and solve.
4. **Check the approximation** and the units.

If you send the actual species, concentrations, and temperature, I'll run the numbers. In demo mode I won't invent a $K$ value."#.to_string();
    }
    if math {
        if t.contains("x e^x") || t.contains("xe^x") {
            return r#"Use integration by parts:

$$\int u\,dv = uv-\int v\,du$$

Pick $u=x$, $dv=e^x\,dx$. Then $du=dx$, $v=e^x$:

$$\int x e^x\,dx = x e^x-\int e^x\,dx = e^x(x-1)+C$$

Check: differentiate $e^x(x-1)$ and you get $xe^x$. ✓"#.to_string();
        }
        return "Tell me the exact expression and I'll show every step. I'll use the calculator tool for the arithmetic and verify the result by substitution or differentiation.".to_string();
    }
    if skill.to_lowercase().contains("coding") || t.contains("code") {
        return r#"Here's a minimal starting point:

```ts
type Message = { role: 'user' | 'assistant'; content: string };

export async function send(messages: Message[]) {
  const res = await fetch('/api/chat', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ messages }),
  });
  if (!res.ok) throw new Error(await res.text());
  return res.body;
}
```

The important part is checking `res.ok` before reading the stream, and keeping the message shape explicit. Want me to adapt this to your provider?"#.to_string();
    }
    if skill.to_lowercase().contains("writing") {
        return "Paste the draft and tell me the audience and the tone you want. I'll preserve your meaning, tighten the structure, and show you what changed.".to_string();
    }
    if skill.to_lowercase().contains("research") {
        return "I'll check the web and come back with a short synthesis plus sources. In demo mode the search tool is live, but the summary is generated locally.".to_string();
    }
    if skill.to_lowercase().contains("physics") {
        return "Write the governing equation first, then substitute. Keep units on every line and distinguish magnitude from direction. Send me the setup and I'll work it through.".to_string();
    }
    let trimmed = text.trim();
    if trimmed.is_empty() {
        return "I'm here. Ask me anything — or add a provider in Settings to use a live model.".to_string();
    }
    if trimmed.len() < 40 && (trimmed.to_lowercase().contains("hi") || trimmed.to_lowercase().contains("hey") || trimmed.to_lowercase().contains("hello")) {
        return "Hey. I'm the local demo model, so I can show you the interface and the tool loop without a key.\n\nWhen you're ready, open **Settings → Providers** and add OpenAI, Anthropic, Gemini, OpenRouter, Groq, DeepSeek, Ollama, or any OpenAI-compatible endpoint. Your keys stay on your server.".to_string();
    }
    format!(
        "I'm running in **demo mode**, so I can't call a real model yet. I can still show you how the app works: streaming, skills, the calculator, artifacts, context compaction, and themes.\n\nYou said: “{}”\n\nAdd a provider in **Settings → Providers** and I'll answer it for real.",
        trimmed.chars().take(220).collect::<String>()
    )
}

fn artifact_html(title: &str, prompt: &str) -> String {
    format!(
        r#"<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>{title}</title>
<style>
  :root {{ color-scheme: dark; }}
  * {{ box-sizing: border-box; }}
  body {{ margin: 0; min-height: 100vh; display: grid; place-items: center; background: #1f1f1e; color: #f0eee7; font: 16px/1.5 ui-sans-serif, system-ui, sans-serif; }}
  main {{ width: min(92vw, 640px); padding: 40px; border: 1px solid #3a3a37; border-radius: 24px; background: #262624; }}
  .pill {{ display: inline-block; padding: 6px 12px; border-radius: 999px; background: #d9775722; color: #e8a086; font-size: 12px; font-weight: 700; letter-spacing: .08em; text-transform: uppercase; }}
  h1 {{ font-size: clamp(28px, 7vw, 48px); line-height: 1.05; margin: 18px 0 12px; letter-spacing: -.03em; }}
  p {{ color: #b9b7ae; margin: 0 0 24px; }}
  button {{ appearance: none; border: 0; border-radius: 999px; padding: 12px 20px; background: #f0eee7; color: #1f1f1e; font-weight: 700; cursor: pointer; }}
  #out {{ margin-top: 18px; color: #e8a086; font-weight: 600; }}
</style>
</head>
<body>
<main>
  <span class="pill">Pocket Claude artifact</span>
  <h1>{title}</h1>
  <p>{prompt}</p>
  <button onclick="document.getElementById('out').textContent = 'It works. This is a live sandboxed artifact.'">Try it</button>
  <div id="out"></div>
</main>
</body>
</html>"#,
        title = html_escape(title),
        prompt = html_escape(prompt),
    )
}

fn html_escape(s: &str) -> String {
    s.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
}

fn chunk_words(text: &str) -> Vec<String> {
    let mut chunks = vec![];
    let mut current = String::new();
    for word in text.split_inclusive(' ') {
        current.push_str(word);
        if current.len() >= 18 {
            chunks.push(std::mem::take(&mut current));
        }
    }
    if !current.is_empty() {
        chunks.push(current);
    }
    if chunks.is_empty() {
        chunks.push(text.to_string());
    }
    chunks
}

fn summarize(prompt: &str) -> String {
    let cleaned = prompt
        .replace("Summarize the following conversation", "")
        .replace("Summary:", "");
    let text = cleaned.split_whitespace().collect::<Vec<_>>().join(" ");
    if text.is_empty() {
        "The conversation covered an earlier exchange that has been compacted.".into()
    } else {
        format!(
            "Earlier in this conversation: {}",
            text.chars().take(600).collect::<String>()
        )
    }
}

#[allow(dead_code)]
fn _unused(_: &LLMMessage) {}
