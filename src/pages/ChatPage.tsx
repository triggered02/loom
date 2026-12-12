import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Calculator,
  Check,
  ChevronDown,
  Clock3,
  FlaskConical,
  Loader2,
  Menu,
  MoreHorizontal,
  Pencil,
  Pin,
  PinOff,
  RefreshCw,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import type {
  Artifact,
  Attachment,
  ChatMessage,
  ConversationDetail,
  MessageStep,
  SSEEvent,
} from '@shared/types';
import { api, ApiError } from '@/lib/api';
import { useApp, prettyModel } from '@/state/AppContext';
import { AssistantMessage, UserMessage } from '@/components/MessageView';
import { Composer } from '@/components/Composer';
import { ModelSheet } from '@/components/ModelSheet';
import { ArtifactViewer } from '@/components/ArtifactViewer';

interface LiveState {
  content: string;
  thinking: string;
  steps: MessageStep[];
  artifactIds: string[];
  usage?: { inputTokens?: number; outputTokens?: number };
  context?: { estimatedTokens: number; budget: number; percent: number };
  error?: string;
}

const EMPTY_LIVE: LiveState = {
  content: '',
  thinking: '',
  steps: [],
  artifactIds: [],
};

function greeting(): string {
  const hour = new Date().getHours();
  if (hour < 5) return 'Still up?';
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  if (hour < 22) return 'Good evening';
  return 'Late night';
}

export function ChatPage() {
  const { id } = useParams();
  const location = useLocation();
  const navigate = useNavigate();
  const {
    conversations,
    providers,
    settings,
    selectedProviderId,
    selectedModel,
    setSelectedModel,
    createChat,
    upsertConversation,
    removeConversation,
    showToast,
    refreshArtifacts,
    setDrawerOpen,
    boot,
  } = useApp();

  const [conversation, setConversation] = useState<ConversationDetail | null>(null);
  const [loading, setLoading] = useState(Boolean(id));
  const [loadError, setLoadError] = useState('');
  const [streaming, setStreaming] = useState(false);
  const [live, setLive] = useState<LiveState>(EMPTY_LIVE);
  const [modelOpen, setModelOpen] = useState(false);
  const [moreOpen, setMoreOpen] = useState(false);
  const [renameOpen, setRenameOpen] = useState(false);
  const [renameValue, setRenameValue] = useState('');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [viewerArtifact, setViewerArtifact] = useState<Artifact | null>(null);
  const [stickToBottom, setStickToBottom] = useState(true);

  const abortRef = useRef<AbortController | null>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const pendingHandled = useRef<string>('');
  const conversationRef = useRef<ConversationDetail | null>(null);

  useEffect(() => {
    conversationRef.current = conversation;
  }, [conversation]);

  useEffect(() => {
    if (!id) {
      setConversation(null);
      setLoading(false);
      setLoadError('');
      return;
    }
    let cancelled = false;
    setLoading(true);
    setLoadError('');
    api
      .conversation(id)
      .then((loaded) => {
        if (cancelled) return;
        setConversation(loaded);
        setSelectedModel(loaded.providerId, loaded.model);
        setLoading(false);
        const state = location.state as { pendingMessage?: { content: string; attachments: Attachment[] } } | null;
        const pending = state?.pendingMessage;
        if (pending && pendingHandled.current !== `${id}:${pending.content}`) {
          pendingHandled.current = `${id}:${pending.content}`;
          navigate(location.pathname, { replace: true, state: null });
          window.setTimeout(() => {
            void sendTo(loaded, pending.content, pending.attachments);
          }, 30);
        }
      })
      .catch((err) => {
        if (cancelled) return;
        setLoading(false);
        setLoadError(err instanceof Error ? err.message : 'Could not load this chat');
      });
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  useEffect(() => {
    const el = scrollRef.current;
    if (!el || !stickToBottom) return;
    const frame = requestAnimationFrame(() => {
      el.scrollTop = el.scrollHeight;
    });
    return () => cancelAnimationFrame(frame);
  }, [conversation?.messages.length, live.content, live.thinking, live.steps.length, stickToBottom]);

  useEffect(() => {
    return () => abortRef.current?.abort();
  }, []);

  const providerName = useMemo(() => {
    if (!conversation) return '';
    return providers.find((p) => p.id === conversation.providerId)?.name ?? '';
  }, [conversation, providers]);

  const activeProviderId = conversation?.providerId || selectedProviderId;
  const activeModel = conversation?.model || selectedModel;

  const sendTo = useCallback(
    async (conv: ConversationDetail, content: string, attachments: Attachment[]) => {
      if (streaming) return;
      const tempId = `temp-${Date.now()}`;
      const optimistic: ChatMessage = {
        id: tempId,
        role: 'user',
        content,
        attachments: attachments.length ? attachments : undefined,
        createdAt: new Date().toISOString(),
      };
      setConversation((current) =>
        current
          ? { ...current, messages: [...current.messages, optimistic] }
          : { ...conv, messages: [...conv.messages, optimistic] },
      );
      setLive(EMPTY_LIVE);
      setStreaming(true);
      setStickToBottom(true);
      const controller = new AbortController();
      abortRef.current = controller;
      let failed = false;
      let aborted = false;

      try {
        for await (const event of api.streamMessage(
          conv.id,
          {
            content,
            attachments,
            providerId: conv.providerId,
            model: conv.model,
          },
          controller.signal,
        )) {
          handleEvent(event);
        }
      } catch (err) {
        if ((err as Error).name === 'AbortError') {
          aborted = true;
        } else {
          failed = true;
          const message = err instanceof ApiError ? err.message : (err as Error).message;
          setLive((current) => ({ ...current, error: message }));
        }
      } finally {
        abortRef.current = null;
        setStreaming(false);
        if (failed || aborted) {
          window.setTimeout(async () => {
            try {
              const fresh = await api.conversation(conv.id);
              setConversation(fresh);
              setLive(EMPTY_LIVE);
            } catch {
              // keep the live message
            }
          }, aborted ? 420 : 120);
        }
      }

      function handleEvent(event: SSEEvent) {
        switch (event.type) {
          case 'start':
            setConversation((current) =>
              current
                ? {
                    ...current,
                    messages: current.messages.map((m) => (m.id === tempId ? event.userMessage : m)),
                  }
                : current,
            );
            break;
          case 'thinking_delta':
            setLive((current) => ({ ...current, thinking: current.thinking + event.text }));
            break;
          case 'delta':
            setLive((current) => ({ ...current, content: current.content + event.text }));
            break;
          case 'tool_start':
            setLive((current) => ({
              ...current,
              steps: [
                ...current.steps,
                {
                  id: event.id,
                  type: event.name === 'use_skill' ? 'skill' : 'tool',
                  name: event.name,
                  label: event.label,
                  status: 'running',
                },
              ],
            }));
            break;
          case 'tool_end':
            setLive((current) => ({
              ...current,
              steps: current.steps.map((step) =>
                step.id === event.id
                  ? {
                      ...step,
                      status: event.ok ? 'done' : 'error',
                      detail: event.detail || event.summary,
                    }
                  : step,
              ),
            }));
            break;
          case 'skill':
            setLive((current) => ({
              ...current,
              steps: current.steps.map((step) =>
                step.name === 'use_skill' ? { ...step, label: `Used ${event.title} skill` } : step,
              ),
            }));
            break;
          case 'artifact':
            setLive((current) => ({
              ...current,
              artifactIds: [...current.artifactIds, event.artifact.id],
            }));
            void refreshArtifacts();
            break;
          case 'usage':
            setLive((current) => ({
              ...current,
              usage: { inputTokens: event.inputTokens, outputTokens: event.outputTokens },
            }));
            break;
          case 'context':
            setLive((current) => ({
              ...current,
              context: {
                estimatedTokens: event.estimatedTokens,
                budget: event.budget,
                percent: event.percent,
              },
            }));
            break;
          case 'title':
            setConversation((current) => (current ? { ...current, title: event.title } : current));
            break;
          case 'done': {
            setConversation((current) =>
              current
                ? {
                    ...current,
                    title: event.conversation.title,
                    messages: [...current.messages, event.message],
                    messageCount: current.messages.length + 1,
                  }
                : current,
            );
            upsertConversation(event.conversation);
            setLive(EMPTY_LIVE);
            void refreshArtifacts();
            if (settings.autoTitle && event.conversation.messageCount <= 2 && !event.conversation.isSample) {
              window.setTimeout(() => {
                void api
                  .generateTitle(event.conversation.id)
                  .then(({ title }) => {
                    setConversation((current) => (current ? { ...current, title } : current));
                    upsertConversation({ ...event.conversation, title });
                  })
                  .catch(() => undefined);
              }, 350);
            }
            break;
          }
          case 'error':
            failed = true;
            setLive((current) => ({ ...current, error: event.message }));
            break;
          default:
            break;
        }
      }
    },
    [refreshArtifacts, settings.autoTitle, streaming, upsertConversation],
  );

  const handleSend = useCallback(
    async (content: string, attachments: Attachment[]) => {
      if (!content.trim() && attachments.length === 0) return;
      const current = conversationRef.current;
      if (current) {
        await sendTo(current, content, attachments);
        return;
      }
      try {
        const created = await createChat();
        navigate(`/c/${created.id}`, {
          replace: true,
          state: { pendingMessage: { content, attachments } },
        });
      } catch (err) {
        showToast(err instanceof Error ? err.message : 'Could not start a chat', 'error');
      }
    },
    [createChat, navigate, sendTo, showToast],
  );

  const regenerate = useCallback(async () => {
    const current = conversationRef.current;
    if (!current || streaming) return;
    setConversation((prev) => {
      if (!prev) return prev;
      const messages = [...prev.messages];
      while (messages.length && messages[messages.length - 1].role === 'assistant') messages.pop();
      return { ...prev, messages };
    });
    setLive(EMPTY_LIVE);
    setStreaming(true);
    setStickToBottom(true);
    const controller = new AbortController();
    abortRef.current = controller;
    let failed = false;
    try {
      for await (const event of api.streamMessage(
        current.id,
        { content: '', regenerate: true, providerId: current.providerId, model: current.model },
        controller.signal,
      )) {
        applyRegenerateEvent(event);
      }
    } catch (err) {
      if ((err as Error).name !== 'AbortError') {
        failed = true;
        showToast(err instanceof Error ? err.message : 'Regeneration failed', 'error');
      }
    } finally {
      abortRef.current = null;
      setStreaming(false);
      if (failed) {
        window.setTimeout(async () => {
          try {
            setConversation(await api.conversation(current.id));
          } catch {
            // ignore
          }
        }, 250);
      }
    }

    function applyRegenerateEvent(event: SSEEvent) {
      switch (event.type) {
        case 'thinking_delta':
          setLive((state) => ({ ...state, thinking: state.thinking + event.text }));
          break;
        case 'delta':
          setLive((state) => ({ ...state, content: state.content + event.text }));
          break;
        case 'tool_start':
          setLive((state) => ({
            ...state,
            steps: [
              ...state.steps,
              {
                id: event.id,
                type: event.name === 'use_skill' ? 'skill' : 'tool',
                name: event.name,
                label: event.label,
                status: 'running',
              },
            ],
          }));
          break;
        case 'tool_end':
          setLive((state) => ({
            ...state,
            steps: state.steps.map((step) =>
              step.id === event.id
                ? { ...step, status: event.ok ? 'done' : 'error', detail: event.detail || event.summary }
                : step,
            ),
          }));
          break;
        case 'skill':
          setLive((state) => ({
            ...state,
            steps: state.steps.map((step) =>
              step.name === 'use_skill' ? { ...step, label: `Used ${event.title} skill` } : step,
            ),
          }));
          break;
        case 'artifact':
          setLive((state) => ({ ...state, artifactIds: [...state.artifactIds, event.artifact.id] }));
          void refreshArtifacts();
          break;
        case 'done':
          setConversation((prev) =>
            prev
              ? {
                  ...prev,
                  title: event.conversation.title,
                  messages: [...prev.messages, event.message],
                  messageCount: prev.messages.length + 1,
                }
              : prev,
          );
          upsertConversation(event.conversation);
          setLive(EMPTY_LIVE);
          break;
        case 'error':
          setLive((state) => ({ ...state, error: event.message }));
          break;
        default:
          break;
      }
    }
  }, [refreshArtifacts, showToast, streaming, upsertConversation]);

  const onSelectModel = useCallback(
    (providerId: string, model: string) => {
      setSelectedModel(providerId, model);
      const current = conversationRef.current;
      if (!current) return;
      setConversation((prev) => (prev ? { ...prev, providerId, model } : prev));
      void api
        .updateConversation(current.id, { providerId, model })
        .then((updated) => {
          upsertConversation(updated);
        })
        .catch((err) => showToast(err instanceof Error ? err.message : 'Could not switch model', 'error'));
    },
    [setSelectedModel, showToast, upsertConversation],
  );

  async function togglePin() {
    const current = conversationRef.current;
    if (!current) return;
    const pinned = !current.pinned;
    setConversation({ ...current, pinned });
    setMoreOpen(false);
    try {
      const updated = await api.updateConversation(current.id, { pinned });
      upsertConversation(updated);
      showToast(pinned ? 'Chat pinned' : 'Chat unpinned', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not pin chat', 'error');
    }
  }

  async function compact() {
    const current = conversationRef.current;
    if (!current) return;
    setMoreOpen(false);
    showToast('Compacting context…');
    try {
      const result = await api.compactConversation(current.id);
      setConversation(result.conversation);
      upsertConversation(result.conversation);
      showToast(result.summary ? 'Context compacted' : 'Nothing old enough to compact', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Compaction failed', 'error');
    }
  }

  async function rename() {
    const current = conversationRef.current;
    if (!current || !renameValue.trim()) return;
    try {
      const updated = await api.updateConversation(current.id, { title: renameValue.trim() });
      setConversation((prev) => (prev ? { ...prev, title: updated.title } : prev));
      upsertConversation(updated);
      setRenameOpen(false);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Rename failed', 'error');
    }
  }

  async function deleteChat() {
    const current = conversationRef.current;
    if (!current) return;
    if (!confirmDelete) {
      setConfirmDelete(true);
      return;
    }
    try {
      await api.deleteConversation(current.id);
      removeConversation(current.id);
      navigate('/');
      showToast('Chat deleted', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Delete failed', 'error');
    }
  }

  const messages = conversation?.messages ?? [];
  const showLive = streaming || Boolean(live.content || live.thinking || live.steps.length || live.error);
  const lastAssistantId = [...messages].reverse().find((m) => m.role === 'assistant')?.id;
  const title = conversation?.title || 'Claude';
  const modelLabel = conversation ? prettyModel(conversation.model) : '';
  const subtitle = conversation
    ? providerName && providerName !== modelLabel
      ? `${providerName} · ${modelLabel}`
      : modelLabel
    : 'New chat';

  if (loadError) {
    return (
      <div className="chat-page">
        <header className="chat-header">
          <button className="header-btn mobile-only" onClick={() => setDrawerOpen(true)} aria-label="Menu">
            <Menu size={19} />
          </button>
          <div className="header-title">
            <h1>Chat unavailable</h1>
          </div>
        </header>
        <div className="empty-state">
          <div className="eyebrow">Error</div>
          <h1>Couldn't open this chat.</h1>
          <p>{loadError}</p>
          <button className="btn primary" onClick={() => navigate('/')}>
            Back to chats
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="chat-page">
      <header className="chat-header">
        <button className="header-btn mobile-only" onClick={() => setDrawerOpen(true)} aria-label="Menu">
          <Menu size={19} />
        </button>
        <div className="header-title">
          <h1>{title}</h1>
        </div>
        <button
          className="header-btn ghost"
          aria-label="Rename chat"
          onClick={() => {
            setRenameValue(conversation?.title || '');
            setRenameOpen(true);
          }}
          disabled={!conversation}
        >
          <Pencil size={17} />
        </button>
        <button
          className="header-btn ghost"
          aria-label="More"
          onClick={() => setMoreOpen(true)}
          disabled={!conversation}
        >
          <MoreHorizontal size={20} />
        </button>
      </header>

      <div
        className="chat-scroll"
        ref={scrollRef}
        onScroll={(event) => {
          const el = event.currentTarget;
          setStickToBottom(el.scrollHeight - el.scrollTop - el.clientHeight < 130);
        }}
      >
        <div className="messages">
          {loading && (
            <div className="empty-state" style={{ paddingBottom: 60 }}>
              <Loader2 size={22} className="spin muted" />
            </div>
          )}

          {!loading && messages.length === 0 && !showLive && (
            <EmptyState
              userName={settings.userName}
              onPick={(text) => void handleSend(text, [])}
            />
          )}

          {messages.map((message) =>
            message.role === 'user' ? (
              <UserMessage key={message.id} message={message} />
            ) : (
              <AssistantMessage
                key={message.id}
                message={message}
                isLast={message.id === lastAssistantId && !showLive}
                onRegenerate={() => void regenerate()}
                onOpenArtifact={(artifact) => setViewerArtifact(artifact)}
                onRetry={() => void regenerate()}
              />
            ),
          )}

          {showLive &&
            (streaming && !live.content && !live.thinking && live.steps.length === 0 && !live.error ? (
              <div className="msg-assistant">
                <div className="typing-dots" aria-label="Claude is thinking">
                  <span />
                  <span />
                  <span />
                </div>
              </div>
            ) : (
              <AssistantMessage
                message={{
                  id: 'live',
                  role: 'assistant',
                  content: live.content,
                  thinking: live.thinking || undefined,
                  steps: live.steps,
                  usage: live.usage,
                  artifactIds: live.artifactIds,
                  context: live.context,
                  error: live.error,
                  createdAt: new Date().toISOString(),
                }}
                streaming={streaming}
                liveThinking={live.thinking}
                liveSteps={live.steps}
                onOpenArtifact={(artifact) => setViewerArtifact(artifact)}
              />
            ))}
        </div>
      </div>

      <div className="composer-dock">
        <Composer
          onSend={handleSend}
          streaming={streaming}
          onStop={() => {
            abortRef.current?.abort();
            setStreaming(false);
          }}
          onOpenModel={() => setModelOpen(true)}
          placeholder={conversation ? 'Ask Claude' : 'Ask Claude anything'}
        />
      </div>

      <ModelSheet
        open={modelOpen}
        onClose={() => setModelOpen(false)}
        onSelect={onSelectModel}
        currentProviderId={activeProviderId}
        currentModel={activeModel}
      />

      {moreOpen && (
        <div className="sheet-backdrop" onClick={() => setMoreOpen(false)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <div className="grow">
                <h2>Chat</h2>
                <div className="sub">{title}</div>
              </div>
              <button className="header-btn ghost" onClick={() => setMoreOpen(false)} aria-label="Close">
                <X size={18} />
              </button>
            </div>
            <div className="sheet-body">
              <div className="sheet-list">
                <button
                  className="sheet-item"
                  onClick={() => {
                    setRenameValue(conversation?.title || '');
                    setMoreOpen(false);
                    setRenameOpen(true);
                  }}
                >
                  <Pencil size={17} />
                  <div className="meta">
                    <strong>Rename</strong>
                  </div>
                </button>
                <button className="sheet-item" onClick={() => void togglePin()}>
                  {conversation?.pinned ? <PinOff size={17} /> : <Pin size={17} />}
                  <div className="meta">
                    <strong>{conversation?.pinned ? 'Unpin from top' : 'Pin to top'}</strong>
                  </div>
                </button>
                <button className="sheet-item" onClick={() => void compact()}>
                  <RefreshCw size={17} />
                  <div className="meta">
                    <strong>Compact context</strong>
                    <span>Summarize older messages to free the window</span>
                  </div>
                </button>
                <button className="sheet-item" onClick={() => void deleteChat()}>
                  <Trash2 size={17} color={confirmDelete ? 'var(--danger)' : undefined} />
                  <div className="meta">
                    <strong style={{ color: confirmDelete ? 'var(--danger)' : undefined }}>
                      {confirmDelete ? 'Tap again to delete' : 'Delete chat'}
                    </strong>
                  </div>
                </button>
              </div>
              {conversationUsage(conversation)}
            </div>
          </div>
        </div>
      )}

      {renameOpen && (
        <div className="sheet-backdrop" onClick={() => setRenameOpen(false)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <h2>Rename chat</h2>
              <button className="header-btn ghost" onClick={() => setRenameOpen(false)} aria-label="Close">
                <X size={18} />
              </button>
            </div>
            <div className="sheet-body">
              <div className="field">
                <label htmlFor="chat-title">Title</label>
                <input
                  id="chat-title"
                  className="input"
                  value={renameValue}
                  onChange={(event) => setRenameValue(event.target.value)}
                  onKeyDown={(event) => {
                    if (event.key === 'Enter') void rename();
                  }}
                  autoFocus
                />
              </div>
            </div>
            <div className="sheet-footer">
              <button className="btn ghost grow" onClick={() => setRenameOpen(false)}>
                Cancel
              </button>
              <button className="btn primary grow" onClick={() => void rename()} disabled={!renameValue.trim()}>
                <Check size={14} /> Save
              </button>
            </div>
          </div>
        </div>
      )}

      {viewerArtifact && <ArtifactViewer artifact={viewerArtifact} onClose={() => setViewerArtifact(null)} />}
    </div>
  );
}

function conversationUsage(conversation: ConversationDetail | null) {
  if (!conversation) return null;
  const last = [...conversation.messages].reverse().find((m) => m.context);
  if (!last?.context) return null;
  return (
    <div className="demo-note" style={{ margin: '16px 2px 0' }}>
      <Clock3 size={14} />
      <div className="grow">
        Context window
        <div style={{ marginTop: 5, height: 4, borderRadius: 4, background: 'var(--border)' }}>
          <div
            style={{
              width: `${Math.min(100, last.context.percent)}%`,
              height: '100%',
              borderRadius: 4,
              background: 'var(--accent)',
            }}
          />
        </div>
      </div>
      <span className="tiny muted">
        {Math.round(last.context.estimatedTokens / 100) / 10}k / {Math.round(last.context.budget / 1000)}k
      </span>
    </div>
  );
}

function EmptyState({ userName, onPick }: { userName: string; onPick: (text: string) => void }) {
  const suggestions = [
    { icon: <FlaskConical size={16} />, text: 'Explain the common-ion effect with AgCl and Ksp' },
    { icon: <Calculator size={16} />, text: 'Solve ∫ x e^x dx step by step' },
    { icon: <Sparkles size={16} />, text: 'Build me a tiny landing page artifact' },
    { icon: <ChevronDown size={16} />, text: 'Compare Arch and Fedora for a dev laptop' },
  ];
  return (
    <div className="empty-state">
      <div className="eyebrow">
        <Sparkles size={13} className="spark" />
        Your models. Your rules.
      </div>
      <h1>
        {greeting()}
        {userName ? `, ${userName}` : ''}.<br />
        What should we <em>figure out?</em>
      </h1>
      <p>
        Ask anything. Claude can load a skill, run a calculation, search the web, remember a fact, or build
        an artifact — without leaving the chat.
      </p>
      <div className="suggestion-grid">
        {suggestions.map((suggestion) => (
          <button className="suggestion" key={suggestion.text} onClick={() => onPick(suggestion.text)}>
            {suggestion.icon}
            {suggestion.text}
          </button>
        ))}
      </div>
    </div>
  );
}
