import { HashRouter, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { useEffect } from 'react';
import { Loader2 } from 'lucide-react';
import { AppProvider, useApp } from '@/state/AppContext';
import { Sidebar, Drawer, BottomNav } from '@/components/Sidebar';
import { ConnectScreen } from '@/components/ConnectScreen';
import { ChatPage } from '@/pages/ChatPage';
import { SettingsPage } from '@/pages/SettingsPage';
import { SearchPage } from '@/pages/SearchPage';
import { ProjectsPage } from '@/pages/ProjectsPage';
import { ArtifactsPage } from '@/pages/ArtifactsPage';
import { CodePage } from '@/pages/CodePage';

function HomeRoute() {
  const { conversations } = useApp();
  if (conversations.length > 0) {
    return <Navigate to={`/c/${conversations[0].id}`} replace />;
  }
  return <ChatPage />;
}

function Shell() {
  const { boot, loading, error, toast } = useApp();
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    const handler = (event: KeyboardEvent) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        navigate('/search');
      }
    };
    window.addEventListener('keydown', handler);
    return () => window.removeEventListener('keydown', handler);
  }, [navigate]);

  if (loading && !boot) {
    return (
      <div className="connect-screen">
        <div style={{ textAlign: 'center' }}>
          <div className="wordmark" style={{ fontFamily: 'var(--font-serif)', fontSize: 52, letterSpacing: '-0.03em' }}>
            Claude
          </div>
          <div className="row" style={{ justifyContent: 'center', marginTop: 16, color: 'var(--muted)', fontSize: 12 }}>
            <Loader2 size={14} className="spin" /> Loading your workspace
          </div>
        </div>
      </div>
    );
  }

  if (!boot || error) {
    return <ConnectScreen />;
  }

  const hideNav = location.pathname.startsWith('/settings') || location.pathname.startsWith('/search');

  return (
    <div className="app-shell">
      <div className="sidebar-desktop">
        <Sidebar variant="desktop" />
      </div>
      <div className="main-area">
        <Routes>
          <Route path="/" element={<HomeRoute />} />
          <Route path="/c/:id" element={<ChatPage />} />
          <Route path="/settings/*" element={<SettingsPage />} />
          <Route path="/search" element={<SearchPage />} />
          <Route path="/projects" element={<ProjectsPage />} />
          <Route path="/artifacts" element={<ArtifactsPage />} />
          <Route path="/code" element={<CodePage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </div>
      <Drawer />
      {!hideNav && <BottomNav />}
      {toast && <div className={`toast ${toast.kind}`}>{toast.message}</div>}
    </div>
  );
}

export default function App() {
  return (
    <HashRouter>
      <AppProvider>
        <Shell />
      </AppProvider>
    </HashRouter>
  );
}
