import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import type {
  Artifact,
  Bootstrap,
  ConversationDetail,
  ConversationSummary,
  Memory,
  ModelOption,
  Project,
  ProviderPublic,
  ServerInfo,
  Settings,
  Skill,
} from '@shared/types';
import { DEFAULT_SETTINGS } from '@shared/types';
import { api, ApiError } from '@/lib/api';
import { applyTheme } from '@/lib/theme';

interface Toast {
  id: number;
  message: string;
  kind: 'info' | 'error' | 'success';
}

interface AppContextValue {
  boot: Bootstrap | null;
  loading: boolean;
  error: ApiError | null;
  refresh: () => Promise<void>;
  settings: Settings;
  providers: ProviderPublic[];
  conversations: ConversationSummary[];
  skills: Skill[];
  projects: Project[];
  artifacts: Artifact[];
  memories: Memory[];
  server: ServerInfo | null;
  demoOnly: boolean;
  updateSettings: (patch: Partial<Settings>, quiet?: boolean) => Promise<void>;
  upsertConversation: (summary: ConversationSummary) => void;
  removeConversation: (id: string) => void;
  createChat: (input?: { providerId?: string; model?: string; projectId?: string; title?: string }) => Promise<ConversationDetail>;
  drawerOpen: boolean;
  setDrawerOpen: (open: boolean) => void;
  selectedProviderId: string;
  selectedModel: string;
  setSelectedModel: (providerId: string, model: string) => void;
  modelOptions: ModelOption[];
  activeModelLabel: string;
  showToast: (message: string, kind?: Toast['kind']) => void;
  toast: Toast | null;
  refreshArtifacts: () => Promise<void>;
  refreshMemories: () => Promise<void>;
  refreshProjects: () => Promise<void>;
  refreshSkills: () => Promise<void>;
  refreshProviders: () => Promise<void>;
}

const AppContext = createContext<AppContextValue | null>(null);

const MODEL_KEY = 'pocket.model';

function readStoredModel(): { providerId: string; model: string } | null {
  try {
    const raw = localStorage.getItem(MODEL_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as { providerId?: string; model?: string };
    if (parsed.providerId && parsed.model) return { providerId: parsed.providerId, model: parsed.model };
  } catch {
    // ignore
  }
  return null;
}

export function AppProvider({ children }: { children: ReactNode }) {
  const [boot, setBoot] = useState<Bootstrap | null>(null);
  const [settings, setSettings] = useState<Settings>(DEFAULT_SETTINGS);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | null>(null);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [toast, setToast] = useState<Toast | null>(null);
  const toastTimer = useRef<number | null>(null);
  const location = useLocation();
  const navigate = useNavigate();

  const [selected, setSelected] = useState<{ providerId: string; model: string }>(() => {
    return readStoredModel() ?? { providerId: '', model: '' };
  });

  const showToast = useCallback((message: string, kind: Toast['kind'] = 'info') => {
    if (toastTimer.current) window.clearTimeout(toastTimer.current);
    setToast({ id: Date.now(), message, kind });
    toastTimer.current = window.setTimeout(() => setToast(null), 3200);
  }, []);

  const refresh = useCallback(async () => {
    try {
      const data = await api.bootstrap();
      setBoot(data);
      setSettings(data.settings);
      setError(null);
      applyTheme(data.settings);
      setSelected((current) => {
        if (current.providerId && data.providers.some((p) => p.id === current.providerId)) {
          return current;
        }
        return {
          providerId: data.settings.defaultProviderId,
          model: data.settings.defaultModel,
        };
      });
    } catch (err) {
      const apiError = err instanceof ApiError ? err : new ApiError((err as Error).message);
      setError(apiError);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  useEffect(() => {
    applyTheme(settings);
  }, [settings]);

  useEffect(() => {
    setDrawerOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    const handler = () => {
      if (drawerOpen) {
        setDrawerOpen(false);
        return true;
      }
      return false;
    };
    (window as unknown as { __pocketHandleBack?: () => boolean }).__pocketHandleBack = handler;
    return () => {
      delete (window as unknown as { __pocketHandleBack?: () => boolean }).__pocketHandleBack;
    };
  }, [drawerOpen]);

  useEffect(() => {
    if (toastTimer.current) window.clearTimeout(toastTimer.current);
    return () => {
      if (toastTimer.current) window.clearTimeout(toastTimer.current);
    };
  }, []);

  const updateSettings = useCallback(
    async (patch: Partial<Settings>, quiet = false) => {
      const previous = settings;
      const next = { ...settings, ...patch };
      setSettings(next);
      applyTheme(next);
      try {
        const saved = await api.updateSettings(patch);
        setSettings(saved);
        applyTheme(saved);
        setBoot((current) => (current ? { ...current, settings: saved } : current));
      } catch (err) {
        setSettings(previous);
        applyTheme(previous);
        if (!quiet) showToast(err instanceof Error ? err.message : 'Could not save settings', 'error');
      }
    },
    [settings, showToast],
  );

  const upsertConversation = useCallback((summary: ConversationSummary) => {
    setBoot((current) => {
      if (!current) return current;
      const rest = current.conversations.filter((c) => c.id !== summary.id);
      const conversations = [summary, ...rest].sort((a, b) => {
        if (a.pinned !== b.pinned) return a.pinned ? -1 : 1;
        return b.updatedAt.localeCompare(a.updatedAt);
      });
      return { ...current, conversations };
    });
  }, []);

  const removeConversation = useCallback((id: string) => {
    setBoot((current) =>
      current ? { ...current, conversations: current.conversations.filter((c) => c.id !== id) } : current,
    );
  }, []);

  const createChat = useCallback(
    async (input?: { providerId?: string; model?: string; projectId?: string; title?: string }) => {
      const providerId = input?.providerId || selected.providerId || settings.defaultProviderId;
      const model = input?.model || selected.model || settings.defaultModel;
      const conversation = await api.createConversation({
        providerId,
        model,
        projectId: input?.projectId,
        title: input?.title,
      });
      const summary: ConversationSummary = {
        id: conversation.id,
        title: conversation.title,
        providerId: conversation.providerId,
        model: conversation.model,
        projectId: conversation.projectId,
        pinned: false,
        archived: false,
        createdAt: conversation.createdAt,
        updatedAt: conversation.updatedAt,
        messageCount: 0,
      };
      upsertConversation(summary);
      navigate(`/c/${conversation.id}`);
      return conversation;
    },
    [navigate, selected.model, selected.providerId, settings.defaultModel, settings.defaultProviderId, upsertConversation],
  );

  const setSelectedModel = useCallback((providerId: string, model: string) => {
    setSelected({ providerId, model });
    localStorage.setItem(MODEL_KEY, JSON.stringify({ providerId, model }));
  }, []);

  const modelOptions = useMemo<ModelOption[]>(() => {
    if (!boot) return [];
    const options: ModelOption[] = [];
    for (const provider of boot.providers) {
      const models = provider.models.length ? provider.models : provider.defaultModel ? [provider.defaultModel] : [];
      for (const model of models) {
        options.push({
          providerId: provider.id,
          providerName: provider.name,
          id: model,
          contextWindow: contextWindowFor(model),
        });
      }
    }
    return options;
  }, [boot]);

  const activeProviderId = selected.providerId || settings.defaultProviderId;
  const activeModel = selected.model || settings.defaultModel;
  const activeModelLabel = prettyModel(activeModel);

  const refreshArtifacts = useCallback(async () => {
    const artifacts = await api.artifacts();
    setBoot((current) => (current ? { ...current, artifacts } : current));
  }, []);

  const refreshMemories = useCallback(async () => {
    const memories = await api.memories();
    setBoot((current) => (current ? { ...current, memories } : current));
  }, []);

  const refreshProjects = useCallback(async () => {
    const projects = await api.projects();
    setBoot((current) => (current ? { ...current, projects } : current));
  }, []);

  const refreshSkills = useCallback(async () => {
    const skills = await api.skills();
    setBoot((current) => (current ? { ...current, skills } : current));
  }, []);

  const refreshProviders = useCallback(async () => {
    const providers = await api.providers();
    setBoot((current) => (current ? { ...current, providers } : current));
  }, []);

  const value: AppContextValue = {
    boot,
    loading,
    error,
    refresh,
    settings,
    providers: boot?.providers ?? [],
    conversations: boot?.conversations ?? [],
    skills: boot?.skills ?? [],
    projects: boot?.projects ?? [],
    artifacts: boot?.artifacts ?? [],
    memories: boot?.memories ?? [],
    server: boot?.server ?? null,
    demoOnly: boot?.server.demoOnly ?? false,
    updateSettings,
    upsertConversation,
    removeConversation,
    createChat,
    drawerOpen,
    setDrawerOpen,
    selectedProviderId: activeProviderId,
    selectedModel: activeModel,
    setSelectedModel,
    modelOptions,
    activeModelLabel,
    showToast,
    toast,
    refreshArtifacts,
    refreshMemories,
    refreshProjects,
    refreshSkills,
    refreshProviders,
  };

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}

export function contextWindowFor(model: string): number {
  const m = model.toLowerCase();
  if (m.includes('claude')) return 200_000;
  if (m.includes('gemini')) return 1_000_000;
  if (m.includes('gpt-4.1') || m.includes('gpt-5')) return 1_000_000;
  if (m.includes('gpt-4o') || m.includes('o3') || m.includes('o4')) return 128_000;
  if (m.includes('deepseek')) return 128_000;
  if (m.includes('pocket-demo')) return 32_000;
  return 128_000;
}

export function prettyModel(model: string): string {
  if (!model) return 'Choose model';
  const known: Record<string, string> = {
    'pocket-demo': 'Demo model',
    'claude-sonnet-4-5': 'Claude Sonnet 4.5',
    'claude-opus-4-1': 'Claude Opus 4.1',
    'claude-haiku-4-5': 'Claude Haiku 4.5',
    'gpt-4o': 'GPT-4o',
    'gpt-4o-mini': 'GPT-4o mini',
    'gemini-2.5-pro': 'Gemini 2.5 Pro',
    'gemini-2.5-flash': 'Gemini 2.5 Flash',
    'deepseek-chat': 'DeepSeek Chat',
    'deepseek-reasoner': 'DeepSeek Reasoner',
  };
  if (known[model]) return known[model];
  return model
    .replace(/^claude-/, 'Claude ')
    .replace(/^gpt-/, 'GPT-')
    .replace(/^gemini-/, 'Gemini ')
    .replace(/^deepseek-/, 'DeepSeek ')
    .split('-')
    .map((part) => (part.length <= 2 ? part.toUpperCase() : part.charAt(0).toUpperCase() + part.slice(1)))
    .join(' ')
    .replace(/(\d) (\d)/g, '$1.$2');
}
