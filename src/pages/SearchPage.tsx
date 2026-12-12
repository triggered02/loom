import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Loader2, Search, X } from 'lucide-react';
import type { SearchHit } from '@shared/types';
import { api } from '@/lib/api';

export function SearchPage() {
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [hits, setHits] = useState<SearchHit[]>([]);
  const [loading, setLoading] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    inputRef.current?.focus();
  }, []);

  useEffect(() => {
    const q = query.trim();
    if (!q) {
      setHits([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    const timer = window.setTimeout(() => {
      api
        .search(q)
        .then(setHits)
        .catch(() => setHits([]))
        .finally(() => setLoading(false));
    }, 220);
    return () => window.clearTimeout(timer);
  }, [query]);

  return (
    <div className="search-page">
      <div className="search-head">
        <button className="header-btn ghost" onClick={() => navigate(-1)} aria-label="Back">
          <ArrowLeft size={19} />
        </button>
        <div className="search-input-wrap">
          <Search size={17} style={{ color: 'var(--muted)' }} />
          <input
            ref={inputRef}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search your chats"
            autoCapitalize="none"
          />
          {query && (
            <button onClick={() => setQuery('')} aria-label="Clear" style={{ color: 'var(--muted)' }}>
              <X size={16} />
            </button>
          )}
        </div>
      </div>
      <div className="search-results">
        {loading && (
          <div className="row muted small-text" style={{ padding: 14 }}>
            <Loader2 size={14} className="spin" /> Searching…
          </div>
        )}
        {!loading && query && hits.length === 0 && (
          <div className="empty-state" style={{ minHeight: 300, paddingBottom: 0 }}>
            <h1 style={{ fontSize: 32 }}>No matches.</h1>
            <p>Try a word from a message, an equation, or a chat title.</p>
          </div>
        )}
        {!loading && !query && (
          <div className="empty-state" style={{ minHeight: 300, paddingBottom: 0 }}>
            <h1 style={{ fontSize: 32 }}>Find it again.</h1>
            <p>Search across every message and title on this server. Nothing leaves your machine.</p>
          </div>
        )}
        {hits.map((hit, index) => (
          <button
            className="search-hit"
            key={`${hit.conversationId}-${index}`}
            onClick={() => navigate(`/c/${hit.conversationId}`)}
          >
            <strong>{hit.title}</strong>
            <p>{hit.snippet}</p>
            <div className="search-meta">
              <span>{hit.role}</span>
              <span>{new Date(hit.updatedAt).toLocaleDateString()}</span>
            </div>
          </button>
        ))}
      </div>
    </div>
  );
}
