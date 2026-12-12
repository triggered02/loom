import { useState } from 'react';
import { ArrowRight, KeyRound, Link2, Loader2, Smartphone } from 'lucide-react';
import { api, ApiError, defaultServerUrl, getServerUrl, getToken, setConnection } from '@/lib/api';
import { useApp } from '@/state/AppContext';

export function ConnectScreen() {
  const { error, refresh } = useApp();
  const [server, setServer] = useState(getServerUrl() || defaultServerUrl());
  const [token, setToken] = useState(getToken());
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState<'connect' | 'pair' | null>(null);
  const [localError, setLocalError] = useState('');

  const message = localError || error?.message || '';
  const needsPair = error?.status === 401;

  async function connect() {
    setLocalError('');
    setBusy('connect');
    setConnection(server, token);
    await refresh();
    setBusy(null);
  }

  async function pair() {
    setLocalError('');
    if (!code.trim()) {
      setLocalError('Enter the 6-digit pair code printed by the server.');
      return;
    }
    setBusy('pair');
    try {
      setConnection(server, '');
      await api.pair(code.trim());
      await refresh();
    } catch (err) {
      const apiError = err instanceof ApiError ? err : new ApiError((err as Error).message);
      setLocalError(apiError.message);
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="connect-screen">
      <div className="connect-card">
        <div className="wordmark">Claude</div>
        <h1>Connect to your Pocket server</h1>
        <p>
          The UI is yours. The models, keys, context and skills live on your own machine. Start the Rust
          server, then pair this device once.
        </p>

        {message && <div className="connect-error">{message}</div>}

        <div className="field">
          <label htmlFor="server">
            <Link2 size={12} style={{ verticalAlign: '-2px', marginRight: 4 }} />
            Server URL
          </label>
          <input
            id="server"
            className="input mono"
            value={server}
            onChange={(e) => setServer(e.target.value)}
            placeholder="http://127.0.0.1:8787"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
          />
          <span className="help">
            Web: leave blank to use this page's origin. Android over USB: use 127.0.0.1 after{' '}
            <code>adb reverse tcp:8787 tcp:8787</code>.
          </span>
        </div>

        {!needsPair && (
          <div className="field">
            <label htmlFor="token">
              <KeyRound size={12} style={{ verticalAlign: '-2px', marginRight: 4 }} />
              Access token <span className="muted">(optional on loopback)</span>
            </label>
            <input
              id="token"
              className="input mono"
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="Paste token if the server is on Wi-Fi"
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
            />
          </div>
        )}

        <button className="btn primary block" onClick={() => void connect()} disabled={busy !== null}>
          {busy === 'connect' ? <Loader2 size={15} className="spin" /> : <ArrowRight size={15} />}
          Connect
        </button>

        <div style={{ height: 16 }} />

        <div className="field">
          <label htmlFor="code">
            <Smartphone size={12} style={{ verticalAlign: '-2px', marginRight: 4 }} />
            Pair code
          </label>
          <div className="row">
            <input
              id="code"
              className="input mono grow"
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="6-digit code"
              inputMode="numeric"
              autoComplete="one-time-code"
            />
            <button className="btn" onClick={() => void pair()} disabled={busy !== null}>
              {busy === 'pair' ? <Loader2 size={14} className="spin" /> : 'Pair'}
            </button>
          </div>
          <span className="help">Printed in the terminal when the Rust server starts.</span>
        </div>
      </div>
      <div className="connect-foot">
        Loopback requests don't need a token. Wi-Fi requests need a pair code or token. Your provider keys
        are encrypted at rest and never sent to the UI.
      </div>
    </div>
  );
}
