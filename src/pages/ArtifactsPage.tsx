import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Code2, Layers, Plus, Trash2 } from 'lucide-react';
import type { Artifact } from '@shared/types';
import { api } from '@/lib/api';
import { useApp } from '@/state/AppContext';
import { ArtifactViewer } from '@/components/ArtifactViewer';

export function ArtifactsPage() {
  const navigate = useNavigate();
  const { artifacts, refreshArtifacts, showToast, createChat } = useApp();
  const [viewing, setViewing] = useState<Artifact | null>(null);

  async function remove(artifact: Artifact) {
    try {
      await api.deleteArtifact(artifact.id);
      await refreshArtifacts();
      showToast('Artifact deleted', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete artifact', 'error');
    }
  }

  return (
    <div className="page">
      <div className="page-top">
        <button className="header-btn ghost" onClick={() => navigate('/')} aria-label="Back">
          <ArrowLeft size={19} />
        </button>
        <h1>Artifacts</h1>
        <button
          className="header-btn ghost"
          aria-label="New artifact"
          onClick={() => void createChat({ title: 'Artifact studio' })}
        >
          <Plus size={20} />
        </button>
      </div>
      <div className="page-content">
        <p className="page-intro">
          Live pages, code, and documents created by the agent. Ask for an artifact in any chat and it lands
          here — rendered, copyable, downloadable.
        </p>
        {artifacts.length === 0 ? (
          <div className="empty-state" style={{ minHeight: 340, paddingBottom: 0 }}>
            <h1 style={{ fontSize: 36 }}>Nothing built yet.</h1>
            <p>Try “build me a tiny landing page artifact” in a chat.</p>
            <button className="btn primary" onClick={() => void createChat()}>
              <Plus size={15} /> Start a chat
            </button>
          </div>
        ) : (
          <div className="artifact-grid">
            {artifacts.map((artifact) => (
              <div className="artifact-tile" key={artifact.id}>
                <button
                  style={{ display: 'block', width: '100%', textAlign: 'left' }}
                  onClick={() => setViewing(artifact)}
                >
                  <div className="artifact-preview">
                    {artifact.language === 'html' ? (
                      <iframe
                        title={artifact.title}
                        srcDoc={artifact.content}
                        sandbox="allow-scripts"
                        tabIndex={-1}
                      />
                    ) : (
                      <div className="code-preview">{artifact.content.slice(0, 900)}</div>
                    )}
                  </div>
                  <div className="artifact-meta">
                    <span
                      style={{
                        width: 30,
                        height: 30,
                        borderRadius: 9,
                        background: 'color-mix(in srgb, var(--accent) 14%, var(--panel-2))',
                        color: 'var(--accent)',
                        display: 'grid',
                        placeItems: 'center',
                        flex: 'none',
                      }}
                    >
                      {artifact.language === 'html' ? <Layers size={15} /> : <Code2 size={15} />}
                    </span>
                    <div className="grow" style={{ minWidth: 0 }}>
                      <strong className="truncate">{artifact.title}</strong>
                      <span>
                        {artifact.language.toUpperCase()} · {new Date(artifact.createdAt).toLocaleDateString()}
                      </span>
                    </div>
                  </div>
                </button>
                <div style={{ padding: '0 10px 10px', display: 'flex', justifyContent: 'flex-end' }}>
                  <button className="mini-btn danger" onClick={() => void remove(artifact)}>
                    <Trash2 size={12} /> Delete
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
      {viewing && <ArtifactViewer artifact={viewing} onClose={() => setViewing(null)} />}
    </div>
  );
}
