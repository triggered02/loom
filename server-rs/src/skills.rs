use crate::config::config;
use crate::models::Skill;
use crate::store::Store;
use std::collections::HashMap;
use std::sync::OnceLock;

static BUILTINS: OnceLock<Vec<Skill>> = OnceLock::new();

fn load_builtins() -> Vec<Skill> {
    BUILTINS
        .get_or_init(|| {
            let dir = &config().skills_dir;
            let mut skills = vec![];
            let Ok(entries) = std::fs::read_dir(dir) else {
                return skills;
            };
            for entry in entries.flatten() {
                let path = entry.path();
                if path.extension().and_then(|e| e.to_str()) != Some("md") {
                    continue;
                }
                let Ok(raw) = std::fs::read_to_string(&path) else {
                    continue;
                };
                let name = path
                    .file_stem()
                    .and_then(|s| s.to_str())
                    .unwrap_or("skill")
                    .to_string();
                let (front, body) = split_frontmatter(&raw);
                let map = parse_frontmatter(&front);
                skills.push(Skill {
                    name: map.get("name").cloned().unwrap_or(name),
                    title: map
                        .get("title")
                        .cloned()
                        .unwrap_or_else(|| "Skill".into()),
                    description: map.get("description").cloned().unwrap_or_default(),
                    triggers: map
                        .get("triggers")
                        .map(|t| {
                            t.trim_matches(['[', ']'])
                                .split(',')
                                .map(|x| x.trim().trim_matches('"').to_lowercase())
                                .filter(|x| !x.is_empty())
                                .collect()
                        })
                        .unwrap_or_default(),
                    instructions: body.trim().to_string(),
                    builtin: true,
                    enabled: true,
                    icon: map.get("icon").cloned(),
                });
            }
            skills.sort_by(|a, b| a.name.cmp(&b.name));
            skills
        })
        .clone()
}

fn split_frontmatter(raw: &str) -> (String, String) {
    let trimmed = raw.trim_start();
    if let Some(rest) = trimmed.strip_prefix("---") {
        if let Some(end) = rest.find("\n---") {
            let front = rest[..end].to_string();
            let body = rest[end + 4..].to_string();
            return (front, body);
        }
    }
    (String::new(), raw.to_string())
}

fn parse_frontmatter(front: &str) -> HashMap<String, String> {
    let mut map = HashMap::new();
    for line in front.lines() {
        if let Some((k, v)) = line.split_once(':') {
            map.insert(k.trim().to_string(), v.trim().to_string());
        }
    }
    map
}

pub async fn get_skills(store: &Store) -> Vec<Skill> {
    let overrides = store.skill_overrides().await;
    let custom = store.custom_skills().await;
    let mut skills: Vec<Skill> = load_builtins()
        .into_iter()
        .map(|mut s| {
            if let Some(enabled) = overrides.get(&s.name) {
                s.enabled = *enabled;
            }
            s
        })
        .collect();
    for mut s in custom {
        if let Some(enabled) = overrides.get(&s.name) {
            s.enabled = *enabled;
        }
        skills.push(s);
    }
    skills
}

pub async fn enabled_skills(store: &Store) -> Vec<Skill> {
    get_skills(store)
        .await
        .into_iter()
        .filter(|s| s.enabled)
        .collect()
}

pub fn skill_catalog_prompt(skills: &[Skill]) -> String {
    skills
        .iter()
        .map(|s| format!("- **{}** ({}): {}", s.name, s.title, s.description))
        .collect::<Vec<_>>()
        .join("\n")
}

pub fn match_skills(text: &str, skills: &[Skill], limit: usize) -> Vec<Skill> {
    let haystack = text.to_lowercase();
    let mut scored: Vec<(f32, Skill)> = skills
        .iter()
        .map(|skill| {
            let mut score = 0.0;
            for trigger in &skill.triggers {
                if !trigger.is_empty() && haystack.contains(&trigger.to_lowercase()) {
                    score += if trigger.contains(' ') { 3.0 } else { 2.0 };
                }
            }
            if !skill.title.is_empty() && haystack.contains(&skill.title.to_lowercase()) {
                score += 4.0;
            }
            (score, skill.clone())
        })
        .filter(|(score, _)| *score > 0.0)
        .collect();
    scored.sort_by(|a, b| b.0.partial_cmp(&a.0).unwrap_or(std::cmp::Ordering::Equal));
    scored.into_iter().take(limit).map(|(_, s)| s).collect()
}

pub fn sanitize_skill(value: &serde_json::Value) -> Result<Skill, String> {
    let raw_name = value
        .get("name")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .trim()
        .to_lowercase();
    let name: String = raw_name
        .chars()
        .map(|c| {
            if c.is_ascii_alphanumeric() || c == '-' || c == '_' {
                c
            } else {
                '-'
            }
        })
        .collect::<String>()
        .split('-')
        .filter(|s| !s.is_empty())
        .collect::<Vec<_>>()
        .join("-");
    if name.is_empty() {
        return Err("Skill name is required".into());
    }
    let triggers = match value.get("triggers") {
        Some(serde_json::Value::Array(items)) => items
            .iter()
            .filter_map(|v| v.as_str())
            .map(|s| s.trim().to_lowercase())
            .filter(|s| !s.is_empty())
            .take(40)
            .collect(),
        Some(serde_json::Value::String(s)) => s
            .split(',')
            .map(|x| x.trim().to_lowercase())
            .filter(|x| !x.is_empty())
            .take(40)
            .collect(),
        _ => vec![],
    };
    Ok(Skill {
        name: name.chars().take(40).collect(),
        title: value
            .get("title")
            .and_then(|v| v.as_str())
            .unwrap_or(&name)
            .chars()
            .take(80)
            .collect(),
        description: value
            .get("description")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .chars()
            .take(300)
            .collect(),
        triggers,
        instructions: value
            .get("instructions")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .chars()
            .take(20_000)
            .collect(),
        builtin: false,
        enabled: value.get("enabled").and_then(|v| v.as_bool()).unwrap_or(true),
        icon: value
            .get("icon")
            .and_then(|v| v.as_str())
            .map(str::to_string),
    })
}
