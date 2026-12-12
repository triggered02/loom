import { useState, type ReactNode } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  BookOpen,
  Brain,
  Check,
  ChevronRight,
  Cpu,
  Database,
  Download,
  Eye,
  EyeOff,
  FileText,
  Globe2,
  KeyRound,
  Layers,
  Loader2,
  Palette,
  Pencil,
  Plus,
  RefreshCw,
  Server,
  Settings2,
  Shield,
  Sparkles,
  Trash2,
  Upload,
  Wifi,
  X,
} from 'lucide-react';
import {
  ACCENTS,
  THEMES,
  type ProviderKind,
  type ProviderPublic,
  type Skill,
  type ThemeId,
} from '@shared/types';
import { api, getServerUrl } from '@/lib/api';
import { useApp, prettyModel, contextWindowFor } from '@/state/AppContext';

export function SettingsPage() {
  const location = useLocation();
  const sub = location.pathname.replace(/^\/settings\/?/, '');
  if (sub === 'providers') return <ProvidersPage />;
  if (sub.startsWith('providers/')) return <ProviderFormPage />;
  if (sub === 'appearance') return <AppearancePage />;
  if (sub === 'chat') return <ChatSettingsPage />;
  if (sub === 'skills') return <SkillsPage />;
  if (sub === 'memory') return <MemoryPage />;
  if (sub === 'data') return <DataPage />;
  if (sub === 'about') return <AboutPage />;
  return <SettingsHome />;
}

function Top({ title, back = '/settings' }: { title: string; back?: string }) {
  const navigate = useNavigate();
  return (
    <div className="settings-top">
      <button className="header-btn ghost" onClick={() => navigate(back)} aria-label="Back">
        <ArrowLeft size={19} />
      </button>
      <h1>{title}</h1>
    </div>
  );
}

function Row({
  icon,
  title,
  subtitle,
  value,
  onClick,
  danger,
  right,
}: {
  icon?: ReactNode;
  title: string;
  subtitle?: string;
  value?: string;
  onClick?: () => void;
  danger?: boolean;
  right?: React.ReactNode;
}) {
  const content = (
    <>
      {icon && <span className="row-icon">{icon}</span>}
      <span className="row-text">
        <strong style={danger ? { color: 'var(--danger)' } : undefined}>{title}</strong>
        {subtitle && <span>{subtitle}</span>}
      </span>
      {value && <span className="row-value">{value}</span>}
      {right}
      {onClick && <ChevronRight size={16} />}
    </>
  );
  if (onClick) {
    return (
      <button className="settings-row" onClick={onClick}>
        {content}
      </button>
    );
  }
  return <div className="settings-row static">{content}</div>;
}

function Toggle({ on, onClick }: { on: boolean; onClick: () => void }) {
  return <button className={`toggle ${on ? 'on' : ''}`} onClick={onClick} aria-pressed={on} />;
}

/* ── Home ───────────────────────────────────────────────────────── */

function SettingsHome() {
  const navigate = useNavigate();
  const { settings, providers, skills, memories, server, updateSettings, showToast, refresh } = useApp();
  const [nameOpen, setNameOpen] = useState(false);
  const [name, setName] = useState(settings.userName);

  const themeName = THEMES.find((t) => t.id === settings.theme)?.name ?? settings.theme;
  const enabledSkills = skills.filter((s) => s.enabled).length;
  const serverAddress = getServerUrl() || window.location.origin;

  async function saveName() {
    await updateSettings({ userName: name.trim() });
    setNameOpen(false);
    showToast('Profile updated', 'success');
  }

  return (
    <div className="settings-page">
      <div className="settings-top">
        <button className="header-btn ghost" onClick={() => navigate('/')} aria-label="Back">
          <ArrowLeft size={19} />
        </button>
        <h1>Settings</h1>
      </div>
      <div className="settings-content">
        <div className="profile-card">
          <div className="avatar">{(settings.userName || 'C').slice(0, 1).toUpperCase()}</div>
          <div className="grow">
            <div className="profile-name">{settings.userName || 'Local profile'}</div>
            <div className="profile-sub">
              {server?.demoOnly ? 'Demo mode · add a provider to go live' : `${providers.length} provider${providers.length === 1 ? '' : 's'} connected`}
            </div>
          </div>
          <button className="header-btn ghost" onClick={() => setNameOpen(true)} aria-label="Edit profile">
            <Pencil size={16} />
          </button>
        </div>

        <div className="settings-section">
          <h2>Workspace</h2>
          <div className="settings-card">
            <Row
              icon={<Server size={16} />}
              title="Models & providers"
              subtitle="OpenAI, Anthropic, Gemini, Ollama, any compatible API"
              value={`${providers.length}`}
              onClick={() => navigate('/settings/providers')}
            />
            <Row
              icon={<Palette size={16} />}
              title="Appearance"
              subtitle="Skins, accent, type and density"
              value={themeName}
              onClick={() => navigate('/settings/appearance')}
            />
            <Row
              icon={<Brain size={16} />}
              title="Chat & context"
              subtitle="Compaction, budget, temperature, system prompt"
              value={`${Math.round(settings.contextBudget * 100)}%`}
              onClick={() => navigate('/settings/chat')}
            />
            <Row
              icon={<Sparkles size={16} />}
              title="Skills"
              subtitle="Auto-invoked instructions and tools"
              value={`${enabledSkills}/${skills.length}`}
              onClick={() => navigate('/settings/skills')}
            />
            <Row
              icon={<Database size={16} />}
              title="Memory"
              subtitle="Durable facts Claude can recall"
              value={`${memories.length}`}
              onClick={() => navigate('/settings/memory')}
            />
          </div>
        </div>

        <div className="settings-section">
          <h2>System</h2>
          <div className="settings-card">
            <Row
              icon={<Shield size={16} />}
              title="Data & privacy"
              subtitle="Export, samples, reset, server details"
              onClick={() => navigate('/settings/data')}
            />
            <Row
              icon={<BookOpen size={16} />}
              title="About Pocket Claude"
              subtitle={`v${server?.version ?? '0.1.0'} · native Rust core`}
              onClick={() => navigate('/settings/about')}
            />
          </div>
        </div>

        <div className="settings-section">
          <h2>Server</h2>
          <div className="settings-card">
            <Row icon={<Wifi size={16} />} title="Status" value={server ? 'Connected' : 'Offline'} />
            <Row
              icon={<Server size={16} />}
              title="Address"
              value={server?.lanUrl || serverAddress}
            />
            <Row
              icon={<KeyRound size={16} />}
              title="Access"
              subtitle={server?.authRequired ? 'Pair code required off loopback' : 'Loopback trusted'}
              value={server?.authRequired ? 'Paired' : 'Local'}
            />
          </div>
        </div>

        <div style={{ height: 20 }} />
      </div>

      {nameOpen && (
        <div className="sheet-backdrop" onClick={() => setNameOpen(false)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <h2>Your name</h2>
              <button className="header-btn ghost" onClick={() => setNameOpen(false)} aria-label="Close">
                <X size={18} />
              </button>
            </div>
            <div className="sheet-body">
              <div className="field">
                <label htmlFor="profile-name">Display name</label>
                <input
                  id="profile-name"
                  className="input"
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                  placeholder="What should Claude call you?"
                  autoFocus
                />
              </div>
            </div>
            <div className="sheet-footer">
              <button className="btn ghost grow" onClick={() => setNameOpen(false)}>
                Cancel
              </button>
              <button className="btn primary grow" onClick={() => void saveName()}>
                Save
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

/* ── Providers ──────────────────────────────────────────────────── */

function providerMark(kind: ProviderKind): string {
  if (kind === 'openai') return 'AI';
  if (kind === 'anthropic') return 'A';
  if (kind === 'gemini') return 'G';
  return 'D';
}

const PROVIDER_PRESETS: Array<{
  id: string;
  label: string;
  kind: ProviderKind;
  baseUrl: string;
  model: string;
  note?: string;
}> = [
  { id: 'openai', label: 'OpenAI', kind: 'openai', baseUrl: 'https://api.openai.com/v1', model: 'gpt-4.1' },
  { id: 'nexus', label: 'Fireworks Nexus', kind: 'openai', baseUrl: 'https://api.fireworks.ai/inference/v1', model: 'auto', note: 'Nexus Auto routes each turn. Use an fw_… key.' },
  { id: 'openrouter', label: 'OpenRouter', kind: 'openai', baseUrl: 'https://openrouter.ai/api/v1', model: 'openai/gpt-4.1' },
  { id: 'groq', label: 'Groq', kind: 'openai', baseUrl: 'https://api.groq.com/openai/v1', model: 'llama-3.3-70b-versatile' },
  { id: 'deepseek', label: 'DeepSeek', kind: 'openai', baseUrl: 'https://api.deepseek.com/v1', model: 'deepseek-chat' },
  { id: 'ollama', label: 'Ollama', kind: 'openai', baseUrl: 'http://127.0.0.1:11434/v1', model: 'llama3.2' },
  { id: 'anthropic', label: 'Anthropic', kind: 'anthropic', baseUrl: 'https://api.anthropic.com', model: 'claude-sonnet-4-5' },
  { id: 'gemini', label: 'Gemini', kind: 'gemini', baseUrl: 'https://generativelanguage.googleapis.com', model: 'gemini-2.5-pro' },
];

function ProvidersPage() {
  const navigate = useNavigate();
  const { providers, settings, refreshProviders, updateSettings, showToast } = useApp();
  const [testing, setTesting] = useState<string | null>(null);
  const [results, setResults] = useState<Record<string, { ok: boolean; message: string }>>({});

  async function test(provider: ProviderPublic) {
    setTesting(provider.id);
    try {
      const result = await api.testProvider(provider.id, provider.defaultModel);
      setResults((current) => ({ ...current, [provider.id]: { ok: true, message: `${result.message} · ${result.latencyMs}ms` } }));
      showToast('Provider connected', 'success');
    } catch (err) {
      setResults((current) => ({
        ...current,
        [provider.id]: { ok: false, message: err instanceof Error ? err.message : 'Test failed' },
      }));
    } finally {
      setTesting(null);
    }
  }

  async function fetchModels(provider: ProviderPublic) {
    try {
      const { models } = await api.providerModels(provider.id);
      await refreshProviders();
      showToast(`${models.length} models found`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not fetch models', 'error');
    }
  }

  async function makeDefault(provider: ProviderPublic) {
    await updateSettings({ defaultProviderId: provider.id, defaultModel: provider.defaultModel });
    showToast(`${provider.name} is now the default`, 'success');
  }

  async function remove(provider: ProviderPublic) {
    if (!window.confirm(`Delete ${provider.name}? Its API key will be removed.`)) return;
    try {
      await api.deleteProvider(provider.id);
      await refreshProviders();
      showToast('Provider deleted', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete provider', 'error');
    }
  }

  return (
    <div className="settings-page">
      <Top title="Providers" />
      <div className="settings-content">
        <p className="page-intro">
          Bring your own keys. The server speaks the native API for each provider, encrypts keys with
          AES-256-GCM, and never exposes them to the UI.
        </p>
        <button className="btn primary block" onClick={() => navigate('/settings/providers/new')}>
          <Plus size={15} /> Add provider
        </button>
        <div style={{ height: 18 }} />
        <div className="settings-card">
          {providers.map((provider) => {
            const isDefault =
              settings.defaultProviderId === provider.id && settings.defaultModel === provider.defaultModel;
            const result = results[provider.id];
            return (
              <div className="provider-card" key={provider.id}>
                <div className="provider-head">
                  <div className="provider-mark">{providerMark(provider.kind)}</div>
                  <div className="provider-info">
                    <strong>{provider.name}</strong>
                    <span>
                      {provider.kind === 'demo' ? 'Local demo · no key' : provider.baseUrl || 'No base URL'}
                    </span>
                  </div>
                  {isDefault && <span className="badge accent">Default</span>}
                  {provider.hasKey && <span className="badge good">{provider.keyHint}</span>}
                </div>
                <div className="provider-actions">
                  {!isDefault && provider.defaultModel && (
                    <button className="btn small ghost" onClick={() => void makeDefault(provider)}>
                      Set default
                    </button>
                  )}
                  {provider.kind !== 'demo' && (
                    <>
                      <button className="btn small" onClick={() => void test(provider)} disabled={testing === provider.id}>
                        {testing === provider.id ? <Loader2 size={12} className="spin" /> : <Wifi size={12} />}
                        Test
                      </button>
                      <button className="btn small" onClick={() => void fetchModels(provider)}>
                        <RefreshCw size={12} /> Models
                      </button>
                    </>
                  )}
                  <button className="btn small ghost" onClick={() => navigate(`/settings/providers/${provider.id}`)}>
                    <Pencil size={12} /> Edit
                  </button>
                  {!provider.builtin && (
                    <button className="btn small danger" onClick={() => void remove(provider)}>
                      <Trash2 size={12} />
                    </button>
                  )}
                </div>
                {result && (
                  <div className="provider-error" style={result.ok ? { color: 'var(--success)', background: 'color-mix(in srgb, var(--success) 8%, transparent)' } : undefined}>
                    {result.message}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}

function ProviderFormPage() {
  const { id } = useParams();
  const isNew = !id || id === 'new';
  const navigate = useNavigate();
  const { providers, refreshProviders, showToast } = useApp();
  const existing = isNew ? undefined : providers.find((p) => p.id === id);
  const [kind, setKind] = useState<ProviderKind>(existing?.kind ?? 'openai');
  const [name, setName] = useState(existing?.name ?? '');
  const [baseUrl, setBaseUrl] = useState(existing?.baseUrl ?? 'https://api.openai.com/v1');
  const [apiKey, setApiKey] = useState('');
  const [showKey, setShowKey] = useState(false);
  const [models, setModels] = useState((existing?.models ?? []).join('\n'));
  const [defaultModel, setDefaultModel] = useState(existing?.defaultModel ?? '');
  const [headers, setHeaders] = useState(
    existing && Object.keys(existing.headers).length ? JSON.stringify(existing.headers, null, 2) : '',
  );
  const [saving, setSaving] = useState(false);
  const [testing, setTesting] = useState(false);
  const [error, setError] = useState('');
  const [savedId, setSavedId] = useState(existing?.id ?? '');
  const [testMessage, setTestMessage] = useState('');

  function chooseKind(next: ProviderKind) {
    setKind(next);
    if (next === 'openai' && (!baseUrl || baseUrl.includes('anthropic') || baseUrl.includes('googleapis'))) {
      setBaseUrl('https://api.openai.com/v1');
    } else if (next === 'anthropic') {
      setBaseUrl('https://api.anthropic.com');
    } else if (next === 'gemini') {
      setBaseUrl('https://generativelanguage.googleapis.com');
    } else if (next === 'demo') {
      setBaseUrl('');
    }
  }

  function parseModels(): string[] {
    return models
      .split(/[\n,]+/)
      .map((m) => m.trim())
      .filter(Boolean);
  }

  async function save(then?: 'test' | 'models') {
    setError('');
    if (!name.trim()) {
      setError('Give the provider a name.');
      return;
    }
    let parsedHeaders: Record<string, string> = {};
    if (headers.trim()) {
      try {
        const value = JSON.parse(headers) as Record<string, unknown>;
        parsedHeaders = Object.fromEntries(Object.entries(value).map(([k, v]) => [k, String(v)]));
      } catch {
        setError('Headers must be a valid JSON object.');
        return;
      }
    }
    setSaving(true);
    try {
      const modelList = parseModels();
      const input = {
        name: name.trim(),
        kind,
        baseUrl,
        models: modelList,
        defaultModel: defaultModel || modelList[0] || '',
        headers: parsedHeaders,
        ...(apiKey.trim() ? { apiKey: apiKey.trim() } : {}),
      };
      let provider: ProviderPublic;
      if (isNew || !savedId) {
        provider = await api.createProvider(input);
      } else {
        provider = await api.updateProvider(savedId, input);
      }
      setSavedId(provider.id);
      await refreshProviders();
      showToast('Provider saved', 'success');
      if (then === 'test') {
        setTesting(true);
        try {
          const result = await api.testProvider(provider.id, provider.defaultModel);
          setTestMessage(`${result.message} · ${result.latencyMs}ms`);
          showToast('Provider connected', 'success');
        } catch (err) {
          setTestMessage(err instanceof Error ? err.message : 'Test failed');
        } finally {
          setTesting(false);
        }
      } else if (then === 'models') {
        try {
          const result = await api.providerModels(provider.id);
          setModels(result.models.join('\n'));
          setDefaultModel((current) => current || result.models[0] || '');
          await refreshProviders();
          showToast(`${result.models.length} models found`, 'success');
        } catch (err) {
          setError(err instanceof Error ? err.message : 'Could not fetch models');
        }
      } else {
        navigate('/settings/providers');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save provider');
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (!savedId || !window.confirm('Delete this provider?')) return;
    try {
      await api.deleteProvider(savedId);
      await refreshProviders();
      navigate('/settings/providers');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete provider', 'error');
    }
  }

  return (
    <div className="settings-page">
      <Top title={isNew ? 'Add provider' : 'Edit provider'} back="/settings/providers" />
      <div className="settings-content">
        <div className="kind-grid">
          {(
            [
              ['openai', 'OpenAI-compatible', 'OpenAI, OpenRouter, Groq, DeepSeek, Ollama, vLLM…'],
              ['anthropic', 'Anthropic', 'Claude messages API'],
              ['gemini', 'Google Gemini', 'Generative Language API'],
              ['demo', 'Demo model', 'Local, no key, for testing'],
            ] as Array<[ProviderKind, string, string]>
          ).map(([value, title, description]) => (
            <button
              key={value}
              className={`kind-card ${kind === value ? 'active' : ''}`}
              onClick={() => chooseKind(value)}
            >
              <strong>{title}</strong>
              <span>{description}</span>
            </button>
          ))}
        </div>

        <div className="field">
          <label>Quick presets</label>
          <div className="preset-row">
            {PROVIDER_PRESETS.map((preset) => (
              <button
                key={preset.id}
                className="preset-chip"
                onClick={() => {
                  setKind(preset.kind);
                  setName(preset.label);
                  setBaseUrl(preset.baseUrl);
                  setDefaultModel(preset.model);
                  setModels(preset.model);
                  setError('');
                }}
              >
                {preset.label}
              </button>
            ))}
          </div>
          {kind === 'openai' && baseUrl.includes('fireworks.ai') && (
            <span className="help">
              Nexus uses the OpenAI-compatible endpoint and the model ID <code>auto</code>. Paste your
              Fireworks <code>fw_…</code> key below.
            </span>
          )}
        </div>

        <div className="field">
          <label htmlFor="provider-name">Name</label>
          <input
            id="provider-name"
            className="input"
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder="OpenRouter, Local Ollama, Work gateway…"
          />
        </div>

        {kind !== 'demo' && (
          <>
            <div className="field">
              <label htmlFor="provider-base">Base URL</label>
              <input
                id="provider-base"
                className="input mono"
                value={baseUrl}
                onChange={(event) => setBaseUrl(event.target.value)}
                placeholder="https://api.openai.com/v1"
                autoCapitalize="none"
                spellCheck={false}
              />
              <span className="help">
                OpenAI-compatible: include <code>/v1</code>. Ollama: <code>http://127.0.0.1:11434/v1</code> on
                the server machine.
              </span>
            </div>

            <div className="field">
              <label htmlFor="provider-key">API key</label>
              <div className="row">
                <input
                  id="provider-key"
                  className="input mono grow"
                  type={showKey ? 'text' : 'password'}
                  value={apiKey}
                  onChange={(event) => setApiKey(event.target.value)}
                  placeholder={existing?.hasKey ? `Saved (${existing.keyHint}) — leave blank to keep` : 'sk-…'}
                  autoCapitalize="none"
                  spellCheck={false}
                />
                <button className="header-btn" onClick={() => setShowKey((v) => !v)} aria-label="Show key">
                  {showKey ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </div>
              <span className="help">Encrypted at rest. Never returned to this UI after saving.</span>
            </div>

            <div className="field">
              <label htmlFor="provider-models">Models</label>
              <textarea
                id="provider-models"
                className="textarea mono"
                value={models}
                onChange={(event) => setModels(event.target.value)}
                placeholder={'gpt-4.1\ngpt-4o-mini'}
                style={{ minHeight: 110 }}
              />
              <span className="help">One per line, or comma-separated. Fetch from the provider if supported.</span>
            </div>

            <div className="field">
              <label htmlFor="provider-default">Default model</label>
              <input
                id="provider-default"
                className="input mono"
                value={defaultModel}
                onChange={(event) => setDefaultModel(event.target.value)}
                placeholder={parseModels()[0] || 'gpt-4.1'}
              />
            </div>

            <details style={{ marginBottom: 16 }}>
              <summary className="small-text muted" style={{ cursor: 'pointer', padding: '4px 0' }}>
                Custom headers (optional)
              </summary>
              <div className="field" style={{ marginTop: 10 }}>
                <textarea
                  className="textarea mono"
                  value={headers}
                  onChange={(event) => setHeaders(event.target.value)}
                  placeholder={'{\n  "HTTP-Referer": "https://your.app",\n  "X-Title": "Pocket Claude"\n}'}
                />
              </div>
            </details>
          </>
        )}

        {error && <div className="provider-error">{error}</div>}
        {testMessage && (
          <div className="provider-error" style={{ color: 'var(--success)', background: 'color-mix(in srgb, var(--success) 8%, transparent)' }}>
            {testMessage}
          </div>
        )}

        <div className="row wrap" style={{ marginTop: 14 }}>
          <button className="btn primary" onClick={() => void save()} disabled={saving}>
            {saving ? <Loader2 size={14} className="spin" /> : <Check size={14} />}
            {isNew ? 'Add provider' : 'Save changes'}
          </button>
          {kind !== 'demo' && (
            <>
              <button className="btn" onClick={() => void save('test')} disabled={saving || testing}>
                {testing ? <Loader2 size={14} className="spin" /> : <Wifi size={14} />}
                Save & test
              </button>
              <button className="btn ghost" onClick={() => void save('models')} disabled={saving}>
                <RefreshCw size={14} /> Fetch models
              </button>
            </>
          )}
          {!isNew && (
            <button className="btn danger" onClick={() => void remove()}>
              <Trash2 size={14} /> Delete
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

/* ── Appearance ─────────────────────────────────────────────────── */

function AppearancePage() {
  const { settings, updateSettings } = useApp();
  return (
    <div className="settings-page">
      <Top title="Appearance" />
      <div className="settings-content">
        <div className="settings-section">
          <h2>Skin</h2>
          <div className="settings-card">
            <div className="theme-grid">
              {THEMES.map((theme) => (
                <button
                  key={theme.id}
                  className={`theme-card ${settings.theme === theme.id ? 'active' : ''}`}
                  onClick={() => void updateSettings({ theme: theme.id as ThemeId })}
                >
                  <div className="theme-swatch">
                    {theme.swatch.map((color) => (
                      <span key={color} style={{ background: color }} />
                    ))}
                  </div>
                  <strong>{theme.name}</strong>
                  <small>{theme.description}</small>
                </button>
              ))}
            </div>
          </div>
        </div>

        <div className="settings-section">
          <h2>Accent</h2>
          <div className="settings-card">
            <div className="accent-row">
              {ACCENTS.map((color) => (
                <button
                  key={color}
                  className={`accent-dot ${settings.accent === color ? 'active' : ''}`}
                  style={{ background: color }}
                  onClick={() => void updateSettings({ accent: color })}
                  aria-label={color}
                />
              ))}
            </div>
          </div>
        </div>

        <div className="settings-section">
          <h2>Reading</h2>
          <div className="settings-card">
            <div style={{ padding: '13px 14px', borderBottom: '1px solid var(--border-soft)' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Text size</strong>
                <span className="small-text muted">{settings.fontSize}px</span>
              </div>
              <input
                type="range"
                min={15}
                max={20}
                step={0.5}
                value={settings.fontSize}
                onChange={(event) => void updateSettings({ fontSize: Number(event.target.value) }, true)}
                style={{ width: '100%', accentColor: 'var(--accent)' }}
              />
            </div>
            <div style={{ padding: '13px 14px', borderBottom: '1px solid var(--border-soft)' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Density</strong>
              </div>
              <div className="segmented">
                <button
                  className={settings.density === 'comfortable' ? 'active' : ''}
                  onClick={() => void updateSettings({ density: 'comfortable' })}
                >
                  Comfortable
                </button>
                <button
                  className={settings.density === 'compact' ? 'active' : ''}
                  onClick={() => void updateSettings({ density: 'compact' })}
                >
                  Compact
                </button>
              </div>
            </div>
            <div style={{ padding: '13px 14px' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>User messages</strong>
              </div>
              <div className="segmented">
                <button
                  className={settings.bubbleStyle === 'claude' ? 'active' : ''}
                  onClick={() => void updateSettings({ bubbleStyle: 'claude' })}
                >
                  Bubble
                </button>
                <button
                  className={settings.bubbleStyle === 'soft' ? 'active' : ''}
                  onClick={() => void updateSettings({ bubbleStyle: 'soft' })}
                >
                  Soft
                </button>
                <button
                  className={settings.bubbleStyle === 'minimal' ? 'active' : ''}
                  onClick={() => void updateSettings({ bubbleStyle: 'minimal' })}
                >
                  Minimal
                </button>
              </div>
            </div>
          </div>
        </div>

        <div className="settings-section">
          <h2>Behavior</h2>
          <div className="settings-card">
            <Row
              icon={<Eye size={16} />}
              title="Show thinking"
              subtitle="Display the model's reasoning trace when available"
              right={<Toggle on={settings.showThinking} onClick={() => void updateSettings({ showThinking: !settings.showThinking })} />}
            />
            <Row
              icon={<Cpu size={16} />}
              title="Show model chip"
              subtitle="The model selector above the composer"
              right={<Toggle on={settings.showModelChip} onClick={() => void updateSettings({ showModelChip: !settings.showModelChip })} />}
            />
            <Row
              icon={<FileText size={16} />}
              title="Enter sends"
              subtitle="Off: Enter adds a new line (mobile-friendly)"
              right={<Toggle on={settings.sendOnEnter} onClick={() => void updateSettings({ sendOnEnter: !settings.sendOnEnter })} />}
            />
          </div>
        </div>
      </div>
    </div>
  );
}

/* ── Chat & context ─────────────────────────────────────────────── */

function ChatSettingsPage() {
  const { settings, updateSettings, modelOptions, setSelectedModel, showToast } = useApp();
  const [mode, setMode] = useState(settings.contextMode);
  const [budget, setBudget] = useState(Math.round(settings.contextBudget * 100));
  const [maxTokens, setMaxTokens] = useState(settings.maxOutputTokens);
  const [temperature, setTemperature] = useState(settings.temperature);
  const [systemPrompt, setSystemPrompt] = useState(settings.systemPrompt);
  const [saving, setSaving] = useState(false);

  const selectedValue = `${settings.defaultProviderId}::${settings.defaultModel}`;

  async function save() {
    setSaving(true);
    await updateSettings({
      contextMode: mode,
      contextBudget: budget / 100,
      maxOutputTokens: maxTokens,
      temperature,
      systemPrompt,
    });
    setSaving(false);
    showToast('Chat settings saved', 'success');
  }

  return (
    <div className="settings-page">
      <Top title="Chat & context" />
      <div className="settings-content">
        <div className="settings-section">
          <h2>Default model</h2>
          <div className="settings-card">
            <div style={{ padding: 14 }}>
              <select
                className="select"
                value={selectedValue}
                onChange={(event) => {
                  const [providerId, ...rest] = event.target.value.split('::');
                  const model = rest.join('::');
                  setSelectedModel(providerId, model);
                  void updateSettings({ defaultProviderId: providerId, defaultModel: model });
                }}
              >
                {modelOptions.map((option) => (
                  <option key={`${option.providerId}::${option.id}`} value={`${option.providerId}::${option.id}`}>
                    {prettyModel(option.id)} — {option.providerName} ({Math.round(option.contextWindow / 1000)}k)
                  </option>
                ))}
              </select>
            </div>
          </div>
        </div>

        <div className="settings-section">
          <h2>Context handling</h2>
          <div className="settings-card">
            <div style={{ padding: 14, borderBottom: '1px solid var(--border-soft)' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>When the window fills</strong>
              </div>
              <div className="segmented">
                <button className={mode === 'summarize' ? 'active' : ''} onClick={() => setMode('summarize')}>
                  Summarize older
                </button>
                <button className={mode === 'trim' ? 'active' : ''} onClick={() => setMode('trim')}>
                  Trim oldest
                </button>
              </div>
              <p className="help" style={{ marginTop: 8 }}>
                Summarize compacts older turns into a running summary (one extra model call). Trim is instant
                and free.
              </p>
            </div>
            <div style={{ padding: 14, borderBottom: '1px solid var(--border-soft)' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Context budget</strong>
                <span className="small-text muted">{budget}% of window</span>
              </div>
              <input
                type="range"
                min={40}
                max={85}
                step={1}
                value={budget}
                onChange={(event) => setBudget(Number(event.target.value))}
                style={{ width: '100%', accentColor: 'var(--accent)' }}
              />
            </div>
            <div style={{ padding: 14 }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Max output</strong>
                <span className="small-text muted">{maxTokens} tokens</span>
              </div>
              <input
                type="range"
                min={512}
                max={8192}
                step={256}
                value={maxTokens}
                onChange={(event) => setMaxTokens(Number(event.target.value))}
                style={{ width: '100%', accentColor: 'var(--accent)' }}
              />
            </div>
          </div>
        </div>

        <div className="settings-section">
          <h2>Generation</h2>
          <div className="settings-card">
            <div style={{ padding: 14 }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Temperature</strong>
                <span className="small-text muted">{temperature.toFixed(1)}</span>
              </div>
              <input
                type="range"
                min={0}
                max={1.5}
                step={0.1}
                value={temperature}
                onChange={(event) => setTemperature(Number(event.target.value))}
                style={{ width: '100%', accentColor: 'var(--accent)' }}
              />
            </div>
            <div style={{ padding: '4px 14px 14px' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Auto-invoke skills</strong>
                <Toggle on={settings.autoSkills} onClick={() => void updateSettings({ autoSkills: !settings.autoSkills })} />
              </div>
              <p className="help">
                The model sees the skill catalog and can call <code>use_skill</code> itself. This also adds a
                lightweight hint for likely matches.
              </p>
            </div>
            <div style={{ padding: '0 14px 14px' }}>
              <div className="row between" style={{ marginBottom: 9 }}>
                <strong style={{ fontSize: 13.5, fontWeight: 620 }}>Auto-title chats</strong>
                <Toggle on={settings.autoTitle} onClick={() => void updateSettings({ autoTitle: !settings.autoTitle })} />
              </div>
            </div>
          </div>
        </div>

        <div className="settings-section">
          <h2>System prompt</h2>
          <div className="settings-card" style={{ padding: 14 }}>
            <textarea
              className="textarea"
              value={systemPrompt}
              onChange={(event) => setSystemPrompt(event.target.value)}
              placeholder="Extra instructions appended to every chat. E.g. 'Be concise. Use SI units. I'm a chemistry student.'"
              style={{ minHeight: 110 }}
            />
          </div>
        </div>

        <button className="btn primary block" onClick={() => void save()} disabled={saving}>
          {saving ? <Loader2 size={14} className="spin" /> : <Check size={14} />} Save changes
        </button>
      </div>
    </div>
  );
}

/* ── Skills ─────────────────────────────────────────────────────── */

function skillIcon(name: string) {
  if (name.includes('chem')) return '⚗️';
  if (name.includes('math')) return '∑';
  if (name.includes('phys')) return '⚛️';
  if (name.includes('code')) return '⌘';
  if (name.includes('writ')) return '✎';
  if (name.includes('research')) return '◎';
  return '✦';
}

function SkillsPage() {
  const { skills, refreshSkills, showToast } = useApp();
  const [editing, setEditing] = useState<Skill | 'new' | null>(null);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [triggers, setTriggers] = useState('');
  const [instructions, setInstructions] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  function open(skill: Skill | 'new') {
    setEditing(skill);
    setError('');
    if (skill === 'new') {
      setTitle('');
      setDescription('');
      setTriggers('');
      setInstructions('');
    } else {
      setTitle(skill.title);
      setDescription(skill.description);
      setTriggers(skill.triggers.join(', '));
      setInstructions(skill.instructions);
    }
  }

  async function toggle(skill: Skill) {
    try {
      await api.updateSkill(skill.name, { enabled: !skill.enabled });
      await refreshSkills();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not update skill', 'error');
    }
  }

  async function save() {
    if (!editing) return;
    setSaving(true);
    setError('');
    try {
      const payload = {
        name: editing === 'new' ? title.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') : editing.name,
        title,
        description,
        triggers,
        instructions,
      };
      if (editing === 'new') await api.createSkill(payload);
      else await api.updateSkill(editing.name, payload);
      await refreshSkills();
      setEditing(null);
      showToast('Skill saved', 'success');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save skill');
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (!editing || editing === 'new') return;
    if (!window.confirm(`Delete the ${editing.title} skill?`)) return;
    try {
      await api.deleteSkill(editing.name);
      await refreshSkills();
      setEditing(null);
      showToast('Skill deleted', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete skill', 'error');
    }
  }

  return (
    <div className="settings-page">
      <Top title="Skills" />
      <div className="settings-content">
        <p className="page-intro">
          Skills are instruction packs the model can load on its own. When a task matches, it calls{' '}
          <code>use_skill</code>, then follows the checklist. Toggle them, inspect them, or write your own.
        </p>
        <button className="btn primary block" onClick={() => open('new')}>
          <Plus size={15} /> New skill
        </button>
        <div style={{ height: 18 }} />
        <div className="settings-card">
          {skills.map((skill) => (
            <div className="skill-row" key={skill.name}>
              <div className="skill-icon">{skillIcon(skill.name)}</div>
              <div className="skill-text">
                <div className="row between">
                  <strong>{skill.title}</strong>
                  <span className="row" style={{ gap: 6 }}>
                    {skill.builtin && <span className="badge">Built-in</span>}
                    <Toggle on={skill.enabled} onClick={() => void toggle(skill)} />
                  </span>
                </div>
                <p>{skill.description}</p>
                <div className="trigger-list">
                  {skill.triggers.slice(0, 7).map((trigger) => (
                    <span className="trigger" key={trigger}>
                      {trigger}
                    </span>
                  ))}
                </div>
                <button className="mini-btn" style={{ marginTop: 6, paddingLeft: 0 }} onClick={() => open(skill)}>
                  <Pencil size={11} /> {skill.builtin ? 'View instructions' : 'Edit'}
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>

      {editing && (
        <div className="sheet-backdrop" onClick={() => setEditing(null)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <h2>{editing === 'new' ? 'New skill' : editing.title}</h2>
              <button className="header-btn ghost" onClick={() => setEditing(null)} aria-label="Close">
                <X size={18} />
              </button>
            </div>
            <div className="sheet-body">
              <div className="field">
                <label htmlFor="skill-title">Title</label>
                <input
                  id="skill-title"
                  className="input"
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                  readOnly={editing !== 'new' && editing.builtin}
                  placeholder="Lab report reviewer"
                />
              </div>
              <div className="field">
                <label htmlFor="skill-desc">Description</label>
                <input
                  id="skill-desc"
                  className="input"
                  value={description}
                  onChange={(event) => setDescription(event.target.value)}
                  readOnly={editing !== 'new' && editing.builtin}
                  placeholder="What this skill is for"
                />
              </div>
              <div className="field">
                <label htmlFor="skill-triggers">Triggers</label>
                <input
                  id="skill-triggers"
                  className="input"
                  value={triggers}
                  onChange={(event) => setTriggers(event.target.value)}
                  readOnly={editing !== 'new' && editing.builtin}
                  placeholder="chemistry, titration, lab, error analysis"
                />
              </div>
              <div className="field">
                <label htmlFor="skill-instructions">Instructions</label>
                <textarea
                  id="skill-instructions"
                  className="textarea mono"
                  value={instructions}
                  onChange={(event) => setInstructions(event.target.value)}
                  readOnly={editing !== 'new' && editing.builtin}
                  style={{ minHeight: 260, fontSize: 12 }}
                />
              </div>
              {error && <div className="provider-error">{error}</div>}
            </div>
            <div className="sheet-footer">
              {editing !== 'new' && !editing.builtin && (
                <button className="btn danger" onClick={() => void remove()}>
                  <Trash2 size={14} />
                </button>
              )}
              <button className="btn ghost grow" onClick={() => setEditing(null)}>
                Close
              </button>
              {(editing === 'new' || !editing.builtin) && (
                <button className="btn primary grow" onClick={() => void save()} disabled={saving || !title.trim()}>
                  Save
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

/* ── Memory ─────────────────────────────────────────────────────── */

function MemoryPage() {
  const { memories, refreshMemories, showToast } = useApp();
  const [text, setText] = useState('');
  const [saving, setSaving] = useState(false);

  async function add() {
    if (!text.trim()) return;
    setSaving(true);
    try {
      await api.createMemory(text.trim());
      setText('');
      await refreshMemories();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not save memory', 'error');
    } finally {
      setSaving(false);
    }
  }

  async function remove(id: string) {
    await api.deleteMemory(id);
    await refreshMemories();
  }

  return (
    <div className="settings-page">
      <Top title="Memory" />
      <div className="settings-content">
        <p className="page-intro">
          Durable facts injected into every chat. The agent can save one with the <code>remember</code> tool;
          you can add or delete them here.
        </p>
        <div className="settings-card" style={{ padding: 14 }}>
          <div className="row">
            <input
              className="input grow"
              value={text}
              onChange={(event) => setText(event.target.value)}
              placeholder="I'm a chemistry student. Use SI units."
              onKeyDown={(event) => {
                if (event.key === 'Enter') void add();
              }}
            />
            <button className="btn primary" onClick={() => void add()} disabled={saving || !text.trim()}>
              <Plus size={14} /> Add
            </button>
          </div>
        </div>
        <div style={{ height: 16 }} />
        <div className="settings-card">
          {memories.length === 0 && <div style={{ padding: 18 }} className="muted small-text">No memories yet.</div>}
          {memories.map((memory) => (
            <div className="settings-row static" key={memory.id}>
              <span className="row-icon">
                <Brain size={15} />
              </span>
              <span className="row-text">
                <strong style={{ fontWeight: 520, fontSize: 13 }}>{memory.text}</strong>
                <span>{new Date(memory.createdAt).toLocaleDateString()}</span>
              </span>
              <button className="mini-btn danger" onClick={() => void remove(memory.id)}>
                <Trash2 size={12} />
              </button>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

/* ── Data ───────────────────────────────────────────────────────── */

function DataPage() {
  const { server, refresh, showToast, conversations } = useApp();
  const [confirmReset, setConfirmReset] = useState(false);
  const serverAddress = getServerUrl() || window.location.origin;

  async function exportData() {
    try {
      const data = await api.exportData();
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `pocket-claude-export-${new Date().toISOString().slice(0, 10)}.json`;
      link.click();
      URL.revokeObjectURL(url);
      showToast('Export downloaded', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Export failed', 'error');
    }
  }

  async function removeSamples() {
    try {
      const result = await api.removeSamples();
      await refresh();
      showToast(`${result.removed} sample chat${result.removed === 1 ? '' : 's'} removed`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not remove samples', 'error');
    }
  }

  async function reset() {
    if (!confirmReset) {
      setConfirmReset(true);
      return;
    }
    try {
      await api.reset();
      await refresh();
      showToast('Workspace reset', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Reset failed', 'error');
    }
  }

  return (
    <div className="settings-page">
      <Top title="Data & privacy" />
      <div className="settings-content">
        <div className="settings-section">
          <h2>Your data</h2>
          <div className="settings-card">
            <Row
              icon={<Download size={16} />}
              title="Export everything"
              subtitle="Chats, settings, skills, projects, memories"
              onClick={() => void exportData()}
            />
            <Row
              icon={<Upload size={16} />}
              title="Remove sample chats"
              subtitle={`${conversations.filter((c) => c.isSample).length} demo conversations`}
              onClick={() => void removeSamples()}
            />
            <Row
              icon={<Trash2 size={16} />}
              title={confirmReset ? 'Tap again to erase everything' : 'Reset workspace'}
              subtitle="Deletes chats, providers, keys, memories and artifacts"
              danger
              onClick={() => void reset()}
            />
          </div>
        </div>

        <div className="settings-section">
          <h2>Server</h2>
          <div className="settings-card">
            <Row icon={<Server size={16} />} title="Version" value={server?.version ?? '0.1.0'} />
            <Row icon={<Wifi size={16} />} title="Server address" value={server?.lanUrl || serverAddress} />
            <Row
              icon={<Shield size={16} />}
              title="Authentication"
              value={server?.authRequired ? 'Pair code' : 'Loopback'}
            />
            <Row icon={<Layers size={16} />} title="Storage" subtitle="JSON on disk · encrypted provider keys" />
          </div>
        </div>

        <div className="demo-note" style={{ marginTop: 18 }}>
          <Shield size={15} />
          <div>
            Provider keys are encrypted with AES-256-GCM using a key stored in{' '}
            <code>data/config.json</code> (0600). Chat content stays in <code>data/db.json</code> on this
            machine. Nothing is sent anywhere except the provider you choose.
          </div>
        </div>
      </div>
    </div>
  );
}

/* ── About ──────────────────────────────────────────────────────── */

function AboutPage() {
  const { server } = useApp();
  return (
    <div className="settings-page">
      <Top title="About" />
      <div className="settings-content">
        <div style={{ textAlign: 'center', padding: '26px 0 30px' }}>
          <div style={{ fontFamily: 'var(--font-serif)', fontSize: 52, letterSpacing: '-0.03em' }}>Claude</div>
          <div className="muted small-text" style={{ marginTop: 4 }}>
            Pocket edition · v{server?.version ?? '0.1.0'}
          </div>
        </div>
        <div className="settings-card">
          <Row icon={<Cpu size={16} />} title="Native core" subtitle="Rust · Axum · Tokio · streaming SSE" value="Fast" />
          <Row icon={<Globe2 size={16} />} title="Interface" subtitle="React · Vite · Claude mobile design language" value="Yours" />
          <Row icon={<Shield size={16} />} title="Keys" subtitle="AES-256-GCM at rest, server-side only" value="Private" />
          <Row icon={<Sparkles size={16} />} title="Agent" subtitle="Skills, tools, context compaction, artifacts" value="Auto" />
        </div>
        <p className="page-intro" style={{ marginTop: 20, textAlign: 'center' }}>
          Built because a chat UI should be a shell around any model — not a lock-in.
        </p>
        <div className="settings-card" style={{ marginTop: 18 }}>
          <Row icon={<BookOpen size={16} />} title="Add a provider" subtitle="OpenAI, Anthropic, Gemini, Ollama, OpenRouter, Groq, DeepSeek, vLLM" onClick={() => (window.location.hash = '#/settings/providers')} />
          <Row icon={<Settings2 size={16} />} title="Keyboard" subtitle="Cmd/Ctrl+K search · Esc closes sheets" />
        </div>
      </div>
    </div>
  );
}
