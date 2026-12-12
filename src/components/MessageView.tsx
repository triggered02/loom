import { useMemo, useState } from 'react';
import {
  Calculator,
  ChevronRight,
  Clock3,
  Code2,
  FileText,
  Globe2,
  Layers,
  RefreshCw,
  Sparkles,
  Wrench,
} from 'lucide-react';
import type { Artifact, Attachment, ChatMessage, MessageStep } from '@shared/types';
import { api } from '@/lib/api';
import { Markdown, CopyButton } from '@/components/Markdown';
import { useApp } from '@/state/AppContext';

export function UserMessage({ message }: { message: ChatMessage }) {
  const attachments = message.attachments ?? [];
  const images = attachments.filter((a) => a.kind === 'image');
  const files = attachments.filter((a) => a.kind !== 'image');
  return (
    <div className="msg-user">
      {images.length > 0 && (
        <div className="user-attachments">
          {images.map((image) => (
            <div className="image-card" key={image.id}>
              <img src={api.assetUrl(image.url)} alt={image.name} loading="lazy" />
            </div>
          ))}
        </div>
      )}
      {files.length > 0 && (
        <div className="user-attachments">
          {files.map((file: Attachment) => (
            <div className="file-card" key={file.id}>
              <FileText size={14} />
              <span>{file.name}</span>
            </div>
          ))}
        </div>
      )}
      {message.content && <div className="user-bubble">{message.content}</div>}
    </div>
  );
}

export function ThinkingChip({
  thinking,
  live,
}: {
  thinking: string;
  live?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const label = useMemo(() => {
    const clean = thinking.replace(/\s+/g, ' ').trim();
    if (!clean) return live ? 'Thinking…' : 'Thought process';
    const first = clean.split(/(?<=[.!?])\s/)[0] || clean;
    return first.length > 52 ? `${first.slice(0, 49)}…` : first;
  }, [thinking, live]);

  return (
    <>
      <button className={`thinking-row ${open ? 'open' : ''} ${live ? 'live' : ''}`} onClick={() => setOpen((v) => !v)}>
        <Clock3 size={15} strokeWidth={1.9} />
        <span className="thinking-label">{label}</span>
        <ChevronRight size={14} className="chev" />
      </button>
      {open && thinking && <div className="thinking-panel">{thinking}</div>}
    </>
  );
}

function stepIcon(step: MessageStep) {
  const name = step.name || '';
  if (step.type === 'skill' || name === 'use_skill') return <Sparkles size={12} />;
  if (name === 'calculator') return <Calculator size={12} />;
  if (name === 'web_search' || name === 'fetch_url') return <Globe2 size={12} />;
  if (name === 'create_artifact') return <Layers size={12} />;
  if (name === 'current_time') return <Clock3 size={12} />;
  if (name === 'remember') return <FileText size={12} />;
  return <Wrench size={12} />;
}

export function StepsRow({ steps }: { steps: MessageStep[] }) {
  if (!steps.length) return null;
  return (
    <div className="steps-row">
      {steps.map((step) => (
        <span key={step.id} className={`step-chip ${step.status}`} title={step.detail || step.label}>
          {stepIcon(step)}
          {step.label}
        </span>
      ))}
    </div>
  );
}

export function ArtifactCard({
  artifact,
  onOpen,
}: {
  artifact: Artifact;
  onOpen: (artifact: Artifact) => void;
}) {
  return (
    <button className="artifact-card" onClick={() => onOpen(artifact)}>
      <span className="art-icon">
        {artifact.language === 'html' ? <Layers size={18} /> : <Code2 size={18} />}
      </span>
      <span className="art-text">
        <strong>{artifact.title}</strong>
        <span>{artifact.language.toUpperCase()} · live artifact</span>
      </span>
      <ChevronRight size={17} />
    </button>
  );
}

export function AssistantMessage({
  message,
  streaming,
  liveThinking,
  liveSteps,
  isLast,
  onRegenerate,
  onOpenArtifact,
  onRetry,
}: {
  message: ChatMessage;
  streaming?: boolean;
  liveThinking?: string;
  liveSteps?: MessageStep[];
  isLast?: boolean;
  onRegenerate?: () => void;
  onOpenArtifact?: (artifact: Artifact) => void;
  onRetry?: () => void;
}) {
  const { artifacts, settings } = useApp();
  const thinking = liveThinking || message.thinking || '';
  const steps = liveSteps ?? message.steps ?? [];
  const artifactIds = message.artifactIds ?? [];
  const linked = artifacts.filter((artifact) => artifactIds.includes(artifact.id));

  return (
    <div className={`msg-assistant ${streaming ? 'streaming' : ''}`}>
      {thinking && settings.showThinking && <ThinkingChip thinking={thinking} live={streaming} />}
      <StepsRow steps={steps} />
      {message.content && (
        <Markdown>
          {message.content + (streaming ? '\u200b' : '')}
        </Markdown>
      )}
      {streaming && <span className="stream-caret" />}
      {linked.map((artifact) => (
        <ArtifactCard
          key={artifact.id}
          artifact={artifact}
          onOpen={(a) => onOpenArtifact?.(a)}
        />
      ))}
      {message.error && (
        <div className="error-card">
          <strong>Generation failed</strong>
          {message.error}
          {onRetry && (
            <div className="error-actions">
              <button className="btn small" onClick={onRetry}>
                <RefreshCw size={12} /> Retry
              </button>
            </div>
          )}
        </div>
      )}
      {!streaming && message.content && (
        <div className="assistant-footer">
          <CopyButton text={message.content} />
          {isLast && onRegenerate && (
            <button className="mini-btn" onClick={onRegenerate}>
              <RefreshCw size={13} /> Regenerate
            </button>
          )}
          {message.usage?.outputTokens ? (
            <span className="mini-btn" style={{ cursor: 'default' }}>
              {message.usage.outputTokens} tokens
            </span>
          ) : null}
        </div>
      )}
    </div>
  );
}
