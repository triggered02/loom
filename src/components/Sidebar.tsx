import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  Archive,
  ChevronRight,
  Grid2x2,
  Layers,
  Code2,
  PenLine,
  Search,
  Settings,
} from 'lucide-react';
import { useApp } from '@/state/AppContext';

export function Sidebar({ variant = 'drawer' }: { variant?: 'drawer' | 'desktop' }) {
  const {
    conversations,
    settings,
    demoOnly,
    updateSettings,
    createChat,
    setDrawerOpen,
    showToast,
  } = useApp();
  const navigate = useNavigate();
  const location = useLocation();
  const [expanded, setExpanded] = useState(false);
  const [creating, setCreating] = useState(false);

  const activeId = location.pathname.startsWith('/c/') ? location.pathname.slice(3) : '';
  const visible = expanded ? conversations : conversations.slice(0, 6);

  function go(path: string) {
    navigate(path);
    setDrawerOpen(false);
  }

  async function newChat() {
    if (creating) return;
    setCreating(true);
    try {
      await createChat();
      setDrawerOpen(false);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not create a chat', 'error');
    } finally {
      setCreating(false);
    }
  }

  return (
    <aside className={`sidebar ${variant === 'desktop' ? 'sidebar--desktop' : 'sidebar--drawer'}`}>
      <div className="wordmark">Claude</div>

      <div className="sidebar-label">Recents</div>
      <div className="recents">
        {visible.length === 0 && (
          <div className="muted small-text" style={{ padding: '8px 14px', lineHeight: 1.5 }}>
            No chats yet. Start one below.
          </div>
        )}
        {visible.map((conversation) => (
          <button
            key={conversation.id}
            className={`recent-item ${conversation.id === activeId ? 'active' : ''}`}
            onClick={() => go(`/c/${conversation.id}`)}
            title={conversation.title}
          >
            <span className="label">{conversation.title}</span>
          </button>
        ))}
      </div>
      {conversations.length > 6 && (
        <button className="show-more" onClick={() => setExpanded((v) => !v)}>
          {expanded ? 'Show less' : 'Show more'}
        </button>
      )}

      <div className="sidebar-more">
        <div className="sidebar-label">More</div>
        <button className="nav-row" onClick={() => go('/settings/providers')}>
          <Grid2x2 size={19} strokeWidth={1.8} />
          Connectors
          <ChevronRight size={15} style={{ marginLeft: 'auto', opacity: 0.45 }} />
        </button>
        <button className="nav-row" onClick={() => go('/projects')}>
          <Archive size={19} strokeWidth={1.8} />
          Projects
          <ChevronRight size={15} style={{ marginLeft: 'auto', opacity: 0.45 }} />
        </button>
        <button className="nav-row" onClick={() => go('/artifacts')}>
          <Layers size={19} strokeWidth={1.8} />
          Artifacts
          <ChevronRight size={15} style={{ marginLeft: 'auto', opacity: 0.45 }} />
        </button>
        <button className="nav-row" onClick={() => go('/code')}>
          <Code2 size={19} strokeWidth={1.8} />
          Code
          <ChevronRight size={15} style={{ marginLeft: 'auto', opacity: 0.45 }} />
        </button>
      </div>

      <div className="sidebar-bottom">
        <button className="icon-circle" aria-label="Settings" onClick={() => go('/settings')}>
          <Settings size={20} strokeWidth={1.8} />
        </button>
        <button className="search-pill" onClick={() => go('/search')}>
          <Search size={18} strokeWidth={2} />
          Search
        </button>
        <button className="icon-circle inverted" aria-label="New chat" onClick={() => void newChat()}>
          <PenLine size={19} strokeWidth={1.9} />
        </button>
      </div>
    </aside>
  );
}

export function Drawer() {
  const { drawerOpen, setDrawerOpen } = useApp();
  return (
    <>
      <div
        className={`drawer-overlay ${drawerOpen ? 'open' : ''}`}
        onClick={() => setDrawerOpen(false)}
        aria-hidden={!drawerOpen}
      />
      <div className={`drawer ${drawerOpen ? 'open' : ''}`} aria-hidden={!drawerOpen}>
        <Sidebar />
      </div>
    </>
  );
}
