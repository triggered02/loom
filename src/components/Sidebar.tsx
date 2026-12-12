import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  Archive,
  ChevronRight,
  Grid2x2,
  Layers,
  MessageCircle,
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

export function BottomNav() {
  const location = useLocation();
  const navigate = useNavigate();
  const { setDrawerOpen } = useApp();
  const path = location.pathname;

  const chatsActive = path === '/' || path.startsWith('/c/');
  return (
    <nav className="bottom-nav" aria-label="Primary">
      <button
        className={`nav-btn ${chatsActive ? 'active' : ''}`}
        aria-label="Chats"
        onClick={() => {
          if (chatsActive) setDrawerOpen(true);
          else navigate('/');
        }}
      >
        <MessageCircle size={23} strokeWidth={1.9} />
      </button>
      <button
        className={`nav-btn ${path.startsWith('/projects') ? 'active' : ''}`}
        aria-label="Projects"
        onClick={() => navigate('/projects')}
      >
        <Archive size={23} strokeWidth={1.9} />
      </button>
      <button
        className={`nav-btn ${path.startsWith('/code') ? 'active' : ''}`}
        aria-label="Code"
        onClick={() => navigate('/code')}
      >
        <svg width="23" height="23" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path
            d="m8.5 8-4 4 4 4M15.5 8l4 4-4 4"
            stroke="currentColor"
            strokeWidth="1.9"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>
      </button>
      <button
        className={`nav-btn ${path.startsWith('/artifacts') ? 'active' : ''}`}
        aria-label="Artifacts"
        onClick={() => navigate('/artifacts')}
      >
        <Layers size={22} strokeWidth={1.9} />
      </button>
    </nav>
  );
}
