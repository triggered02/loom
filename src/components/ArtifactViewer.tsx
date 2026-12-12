import { useEffect } from 'react';
import { ArrowLeft, Copy, Download, ExternalLink } from 'lucide-react';
import type { Artifact } from '@shared/types';
import { Markdown } from '@/components/Markdown';

export function ArtifactViewer({
  artifact,
  onClose,
}: {
  artifact: Artifact;
  onClose: () => void;
}) {
  useEffect(() => {
    const handler = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handler);
    return () => window.removeEventListener('keydown', handler);
  }, [onClose]);

  function download() {
    const ext =
      artifact.language === 'html'
        ? 'html'
        : artifact.language === 'markdown'
          ? 'md'
          : artifact.language || 'txt';
    const blob = new Blob([artifact.content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `${artifact.title.replace(/[^a-z0-9-_]+/gi, '-').toLowerCase()}.${ext}`;
    link.click();
    URL.revokeObjectURL(url);
  }

  const isHtml = artifact.language === 'html' || artifact.language === 'svg';
  const isMarkdown = artifact.language === 'markdown' || artifact.language === 'md';

  return (
    <div className="viewer-backdrop">
      <div className="viewer-top">
        <button className="header-btn ghost" onClick={onClose} aria-label="Back">
          <ArrowLeft size={19} />
        </button>
        <h2>{artifact.title}</h2>
        <button
          className="header-btn ghost"
          aria-label="Copy source"
          onClick={() => void navigator.clipboard.writeText(artifact.content)}
        >
          <Copy size={17} />
        </button>
        <button className="header-btn ghost" aria-label="Download" onClick={download}>
          <Download size={17} />
        </button>
        {isHtml && (
          <button
            className="header-btn ghost"
            aria-label="Open in new tab"
            onClick={() => {
              const blob = new Blob([artifact.content], { type: 'text/html' });
              window.open(URL.createObjectURL(blob), '_blank', 'noopener');
            }}
          >
            <ExternalLink size={17} />
          </button>
        )}
      </div>
      <div className="viewer-body" style={isHtml ? undefined : { background: 'var(--bg)' }}>
        {isHtml ? (
          <iframe
            title={artifact.title}
            srcDoc={artifact.content}
            sandbox="allow-scripts allow-forms allow-modals allow-popups"
          />
        ) : isMarkdown ? (
          <div style={{ height: '100%', overflow: 'auto', padding: 22, maxWidth: 820, margin: '0 auto' }}>
            <Markdown>{artifact.content}</Markdown>
          </div>
        ) : (
          <pre className="viewer-code">{artifact.content}</pre>
        )}
      </div>
    </div>
  );
}
