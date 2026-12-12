use crate::models::*;
use crate::store::{Db, DbMeta};
use crate::util::{ago, new_id, now_iso};
use std::collections::HashMap;

fn user(content: &str, at: &str) -> ChatMessage {
    ChatMessage {
        id: new_id(),
        role: "user".into(),
        content: content.into(),
        attachments: None,
        thinking: None,
        tool_calls: None,
        tool_results: None,
        steps: None,
        usage: None,
        provider_id: None,
        model: None,
        created_at: at.into(),
        stopped: false,
        error: None,
        artifact_ids: None,
        context: None,
    }
}

fn assistant(content: &str, at: &str, thinking: Option<&str>, skill: Option<(&str, &str)>) -> ChatMessage {
    ChatMessage {
        id: new_id(),
        role: "assistant".into(),
        content: content.into(),
        attachments: None,
        thinking: thinking.map(str::to_string),
        tool_calls: None,
        tool_results: None,
        steps: skill.map(|(name, label)| {
            vec![MessageStep {
                id: new_id(),
                step_type: "skill".into(),
                name: Some(name.into()),
                label: label.into(),
                detail: None,
                status: "done".into(),
            }]
        }),
        usage: Some(UsageTokens {
            input_tokens: Some(640),
            output_tokens: Some(280),
        }),
        provider_id: Some("demo".into()),
        model: Some("pocket-demo".into()),
        created_at: at.into(),
        stopped: false,
        error: None,
        artifact_ids: None,
        context: None,
    }
}

fn conversation(title: &str, created: &str, updated: &str, messages: Vec<ChatMessage>) -> Conversation {
    Conversation {
        id: new_id(),
        title: title.into(),
        provider_id: "demo".into(),
        model: "pocket-demo".into(),
        project_id: None,
        pinned: false,
        archived: false,
        created_at: created.into(),
        updated_at: updated.into(),
        message_count: messages.len(),
        last_message_preview: None,
        is_sample: Some(true),
        messages,
        summary: None,
        summary_through: None,
        compacted_at: None,
    }
}

pub fn seed_database(empty: bool) -> Db {
    let ts = now_iso();
    let conversations = if empty {
        vec![]
    } else {
        sample_conversations()
    };
    Db {
        version: 1,
        providers: vec![ProviderRecord {
            id: "demo".into(),
            name: "Demo model".into(),
            kind: ProviderKind::Demo,
            base_url: String::new(),
            api_key_enc: String::new(),
            models: vec!["pocket-demo".into()],
            default_model: "pocket-demo".into(),
            headers: HashMap::new(),
            created_at: ts.clone(),
            updated_at: ts.clone(),
            builtin: true,
        }],
        conversations,
        settings: Settings {
            default_provider_id: "demo".into(),
            default_model: "pocket-demo".into(),
            ..Settings::default()
        },
        custom_skills: vec![],
        skill_overrides: HashMap::new(),
        projects: vec![],
        artifacts: vec![],
        memories: vec![],
        usage: Usage::default(),
        meta: DbMeta {
            created_at: ts,
            sample_seeded: !empty,
        },
    }
}

fn sample_conversations() -> Vec<Conversation> {
    let chemistry = r#"Common-ion effect, without the hand-waving:

$$K_{sp}=[\mathrm{Ag^+}][\mathrm{Cl^-}]=1.8\times10^{-10}$$

In 0.10 M NaCl, chloride is already ~0.10 M. The amount that dissolves is tiny, so:

$$[\mathrm{Ag^+}]=\frac{K_{sp}}{0.10}=1.8\times10^{-9}\ \mathrm{M}$$

That is the solubility $s$ in this solution. In pure water, $s=\sqrt{K_{sp}}=1.3\times10^{-5}\ \mathrm{M}$ — roughly **7,000× larger**.

The intuition: adding $\mathrm{Cl^-}$ pushes

$$\mathrm{AgCl(s)\rightleftharpoons Ag^+(aq)+Cl^-(aq)}$$

to the left. But the calculation never needs that story; $K_{sp}$ is enough.

One catch: if you dissolve AgCl in 0.10 M NaCl, $[\mathrm{Cl^-}]$ stays 0.10 M because $s \ll 0.10$. That approximation is what makes the division valid."#;

    let math = r#"Use integration by parts:

$$\int u\,dv = uv-\int v\,du$$

Pick $u=x$, $dv=e^x\,dx$. Then $du=dx$, $v=e^x$:

$$\int x e^x\,dx = x e^x-\int e^x\,dx = x e^x-e^x+C$$

$$= e^x(x-1)+C$$

Check by differentiating: $e^x(x-1)+e^x=xe^x$. ✓"#;

    let linux = r#"For your constraints — current packages, but not a second job — **Fedora Workstation** is the better default.

**Fedora**
- Newer kernels, Mesa, GNOME, and toolchains than Ubuntu LTS.
- `dnf` + COPR covers most “I need the newest X” cases.
- Upgrades are reliable; every 6 months, one command.
- SELinux is on by default, which occasionally makes you learn something.

**Arch**
- Unmatched package freshness and the AUR.
- You own every merge conflict. A random Tuesday update can break your display manager.
- Great if tweaking the system *is* the hobby; bad if you need to ship code.

**My pick:** Fedora. If you want Arch’s package selection without the maintenance, try **Fedora + Distrobox** (or Toolbx) for AUR-ish tools. If you specifically need a rolling release, **openSUSE Tumbleweed** is the calmer Arch-adjacent option."#;

    let buffer = r#"Henderson–Hasselbalch:

$$\mathrm{pH}=\mathrm{p}K_a+\log_{10}\frac{[\mathrm{A^-}]}{[\mathrm{HA}]}$$

Both concentrations are 0.10 M, so the ratio is 1 and $\log_{10}(1)=0$:

$$\mathrm{pH}=4.76$$

The acetate buffer is equimolar, so it is at its maximum buffer capacity. If you add a little strong acid, it converts $\mathrm{A^-}$ to $\mathrm{HA}$; the ratio shifts, but pH barely moves until one component is used up."#;

    let velocity = r#"Given

$$v(r)=2\left(1-\frac{r^2}{R^2}\right)$$

differentiate with respect to $r$:

$$\frac{dv}{dr}=2\left(-\frac{2r}{R^2}\right)=-\frac{4r}{R^2}$$

At $r=R/2$:

$$\left.\frac{dv}{dr}\right|_{r=R/2}=-\frac{4(R/2)}{R^2}=-\frac{2}{R}\ \mathrm{s^{-1}}$$

The negative sign means velocity decreases as you move outward (toward the wall). The magnitude is $2/R\ \mathrm{s^{-1}}$."#;

    vec![
        conversation(
            "Chemistry skill",
            &ago(2, 12),
            &ago(0, 18),
            vec![
                user(
                    "Why does AgCl become less soluble in 0.1 M NaCl? I get Ksp but the common-ion part confuses me.",
                    &ago(2, 12),
                ),
                assistant(
                    chemistry,
                    &ago(2, 11),
                    Some("Reviewing the saturated solution equilibrium and the common-ion approximation. The chloride contribution from AgCl is negligible next to 0.10 M."),
                    Some(("chemistry", "Used Chemistry skill")),
                ),
            ],
        ),
        conversation(
            "Math skill",
            &ago(3, 40),
            &ago(1, 22),
            vec![
                user(
                    "Solve ∫ x e^x dx and show the integration by parts.",
                    &ago(3, 40),
                ),
                assistant(
                    math,
                    &ago(3, 39),
                    Some("Setting up integration by parts with u = x, dv = e^x dx."),
                    Some(("math", "Used Math skill")),
                ),
            ],
        ),
        conversation(
            "Linux distro choice (Arch vs Fedora)",
            &ago(5, 5),
            &ago(2, 7),
            vec![
                user(
                    "Arch or Fedora for a dev laptop? I want current packages but not a second job.",
                    &ago(5, 5),
                ),
                assistant(
                    linux,
                    &ago(5, 3),
                    Some("Weighing package freshness against maintenance burden for a working developer."),
                    None,
                ),
            ],
        ),
        conversation(
            "Buffer solutions and pKa",
            &ago(6, 30),
            &ago(3, 2),
            vec![
                user(
                    "Calculate the pH of 0.1 M acetic acid + 0.1 M sodium acetate. pKa = 4.76.",
                    &ago(6, 30),
                ),
                assistant(
                    buffer,
                    &ago(6, 29),
                    None,
                    Some(("chemistry", "Used Chemistry skill")),
                ),
            ],
        ),
        conversation(
            "Velocity gradient question",
            &ago(8, 10),
            &ago(4, 15),
            vec![
                user(
                    "In a pipe, the velocity profile is v = 2(1 - r²/R²) m/s. Find the velocity gradient at r = R/2.",
                    &ago(8, 10),
                ),
                assistant(
                    velocity,
                    &ago(8, 9),
                    None,
                    Some(("physics", "Used Physics skill")),
                ),
            ],
        ),

        conversation(
            "Greetings and small talk",
            &ago(1, 5),
            &ago(1, 3),
            vec![
                user("hey", &ago(1, 5)),
                assistant(
                    "Hey. I'm your local demo model — your models, your rules.\n\nI can reason through a problem, load a skill when it helps, run calculations, search the web, remember a fact, or build an artifact. What are we working on?",
                    &ago(1, 4),
                    None,
                    None,
                ),
            ],
        ),
        conversation(
            "Chemistry skill request",
            &ago(4, 20),
            &ago(4, 18),
            vec![
                user("Can you be my chemistry tutor for this semester?", &ago(4, 20)),
                assistant(
                    "Yes. I'll keep it rigorous: balanced equations first, units on every line, and no invented constants.\n\nFor each problem, send the full question and any data given. If something is ambiguous — temperature, phase, concentration units — I'll state the assumption and solve the well-posed version. I can also load the **Chemistry** skill for equilibrium, stoichiometry, organic mechanisms, and lab calculations.",
                    &ago(4, 18),
                    Some("A tutor setup needs a clear contract: show work, check approximations, never fabricate constants."),
                    Some(("chemistry", "Used Chemistry skill")),
                ),
            ],
        ),
        conversation(
            "Physics problem proofreading",
            &ago(6, 10),
            &ago(6, 8),
            vec![
                user("Can you check my projectile work? I got v = 12 m/s at 35 degrees and range 14 m.", &ago(6, 10)),
                assistant(
                    "I can check it, but I need the launch height and whether 12 m/s is the initial speed or a component.\n\nFor a level launch,\n\n$$R=\\frac{v_0^2\\sin 2\\theta}{g}$$\n\nWith $v_0=12$ m/s and $\\theta=35^\\circ$, $R\\approx 13.8$ m — close to your 14 m. If the launch height is not zero, the range changes. Send the full setup and I'll check the algebra line by line.",
                    &ago(6, 8),
                    None,
                    Some(("physics", "Used Physics skill")),
                ),
            ],
        ),
    ]
}
