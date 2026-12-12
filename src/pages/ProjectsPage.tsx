import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, MessageSquarePlus, Pencil, Plus, Trash2, X } from 'lucide-react';
import type { Project } from '@shared/types';
import { api } from '@/lib/api';
import { useApp } from '@/state/AppContext';

export function ProjectsPage() {
  const navigate = useNavigate();
  const { projects, refreshProjects, createChat, showToast } = useApp();
  const [editing, setEditing] = useState<Project | 'new' | null>(null);
  const [name, setName] = useState('');
  const [emoji, setEmoji] = useState('📁');
  const [instructions, setInstructions] = useState('');
  const [saving, setSaving] = useState(false);

  function openNew() {
    setEditing('new');
    setName('');
    setEmoji('📁');
    setInstructions('');
  }

  function openEdit(project: Project) {
    setEditing(project);
    setName(project.name);
    setEmoji(project.emoji);
    setInstructions(project.instructions);
  }

  async function save() {
    if (!name.trim()) return;
    setSaving(true);
    try {
      if (editing === 'new') {
        await api.createProject({ name: name.trim(), emoji, instructions });
      } else if (editing) {
        await api.updateProject(editing.id, { name: name.trim(), emoji, instructions });
      }
      await refreshProjects();
      setEditing(null);
      showToast('Project saved', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not save project', 'error');
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (!editing || editing === 'new') return;
    try {
      await api.deleteProject(editing.id);
      await refreshProjects();
      setEditing(null);
      showToast('Project deleted', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete project', 'error');
    }
  }

  async function startChat(project: Project) {
    try {
      await createChat({ projectId: project.id });
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not start chat', 'error');
    }
  }

  return (
    <div className="page">
      <div className="page-top">
        <button className="header-btn ghost" onClick={() => navigate('/')} aria-label="Back">
          <ArrowLeft size={19} />
        </button>
        <h1>Projects</h1>
        <button className="header-btn ghost" onClick={openNew} aria-label="New project">
          <Plus size={20} />
        </button>
      </div>
      <div className="page-content">
        <p className="page-intro">
          Projects keep a chat on-rails. Add standing instructions once — tone, stack, conventions, sources —
          and every conversation inside the project follows them.
        </p>
        {projects.length === 0 ? (
          <div className="empty-state" style={{ minHeight: 340, paddingBottom: 0 }}>
            <h1 style={{ fontSize: 36 }}>Give a chat a home.</h1>
            <p>Create a project for a thesis, a codebase, a client, or a course.</p>
            <button className="btn primary" onClick={openNew}>
              <Plus size={15} /> New project
            </button>
          </div>
        ) : (
          <div className="project-grid">
            {projects.map((project) => (
              <div className="project-card" key={project.id}>
                <div className="project-emoji">{project.emoji}</div>
                <div className="grow">
                  <strong>{project.name}</strong>
                  <p>{project.instructions || 'No standing instructions yet.'}</p>
                  <div className="row" style={{ marginTop: 10, gap: 6 }}>
                    <button className="btn small" onClick={() => void startChat(project)}>
                      <MessageSquarePlus size={13} /> New chat
                    </button>
                    <button className="btn small ghost" onClick={() => openEdit(project)}>
                      <Pencil size={12} /> Edit
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {editing && (
        <div className="sheet-backdrop" onClick={() => setEditing(null)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="sheet-header">
              <h2>{editing === 'new' ? 'New project' : 'Edit project'}</h2>
              <button className="header-btn ghost" onClick={() => setEditing(null)} aria-label="Close">
                <X size={18} />
              </button>
            </div>
            <div className="sheet-body">
              <div className="row" style={{ alignItems: 'flex-end' }}>
                <div className="field" style={{ width: 72 }}>
                  <label htmlFor="project-emoji">Icon</label>
                  <input
                    id="project-emoji"
                    className="input"
                    value={emoji}
                    onChange={(event) => setEmoji(event.target.value.slice(0, 4))}
                    style={{ textAlign: 'center', fontSize: 20 }}
                  />
                </div>
                <div className="field grow">
                  <label htmlFor="project-name">Name</label>
                  <input
                    id="project-name"
                    className="input"
                    value={name}
                    onChange={(event) => setName(event.target.value)}
                    placeholder="Thesis, Client work, Physics 201…"
                  />
                </div>
              </div>
              <div className="field">
                <label htmlFor="project-instructions">Standing instructions</label>
                <textarea
                  id="project-instructions"
                  className="textarea"
                  value={instructions}
                  onChange={(event) => setInstructions(event.target.value)}
                  placeholder="Be concise. Use SI units. Prefer primary sources. The stack is TypeScript + Postgres."
                />
                <span className="help">These are injected into the system prompt for every chat in this project.</span>
              </div>
            </div>
            <div className="sheet-footer">
              {editing !== 'new' && (
                <button className="btn danger" onClick={() => void remove()}>
                  <Trash2 size={14} />
                </button>
              )}
              <button className="btn ghost grow" onClick={() => setEditing(null)}>
                Cancel
              </button>
              <button className="btn primary grow" onClick={() => void save()} disabled={saving || !name.trim()}>
                Save
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
