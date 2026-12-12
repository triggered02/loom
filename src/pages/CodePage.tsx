import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Check, Copy, Play, RotateCcw } from 'lucide-react';

const DEFAULT_CODE = `<!doctype html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <style>
    body {
      margin: 0; min-height: 100vh; display: grid; place-items: center;
      background: #1f1f1e; color: #f0eee7;
      font: 16px/1.5 ui-sans-serif, system-ui, sans-serif;
    }
    .card {
      padding: 36px; border: 1px solid #3a3a37; border-radius: 22px;
      background: #262624; text-align: center; max-width: 360px;
    }
    h1 { font-size: 32px; letter-spacing: -0.03em; margin: 0 0 8px; }
    p { color: #9b9a93; margin: 0 0 20px; }
    button {
      border: 0; border-radius: 999px; padding: 11px 18px;
      background: #d97757; color: white; font-weight: 700; cursor: pointer;
    }
  </style>
</head>
<body>
  <div class="card">
    <h1>Hello from the sandbox</h1>
    <p>Edit the HTML on the left. Hit Run. It renders in a locked iframe.</p>
    <button onclick="this.textContent = 'It works.'">Click me</button>
  </div>
</body>
</html>`;

export function CodePage() {
  const navigate = useNavigate();
  const [code, setCode] = useState(() => localStorage.getItem('pocket.code') ?? DEFAULT_CODE);
  const [runCode, setRunCode] = useState(code);
  const [copied, setCopied] = useState(false);

  function update(value: string) {
    setCode(value);
    localStorage.setItem('pocket.code', value);
  }

  return (
    <div className="page code-page">
      <div className="page-top">
        <button className="header-btn ghost" onClick={() => navigate('/')} aria-label="Back">
          <ArrowLeft size={19} />
        </button>
        <h1>Code</h1>
        <button
          className="header-btn ghost"
          aria-label="Copy"
          onClick={() => {
            void navigator.clipboard.writeText(code).then(() => {
              setCopied(true);
              window.setTimeout(() => setCopied(false), 1200);
            });
          }}
        >
          {copied ? <Check size={18} /> : <Copy size={18} />}
        </button>
        <button className="header-btn ghost" aria-label="Reset" onClick={() => update(DEFAULT_CODE)}>
          <RotateCcw size={18} />
        </button>
        <button className="btn small primary" onClick={() => setRunCode(code)}>
          <Play size={13} /> Run
        </button>
      </div>
      <div className="page-content">
        <p className="page-intro">
          A local scratchpad. It runs entirely in a sandboxed iframe on your phone — no server execution, no
          uploads.
        </p>
        <div className="code-layout">
          <div className="code-panel">
            <div className="code-panel-head">
              <span className="badge accent">HTML</span>
              <span className="grow" />
              <span>{code.length} chars</span>
            </div>
            <textarea
              className="code-editor"
              value={code}
              onChange={(event) => update(event.target.value)}
              spellCheck={false}
              autoCapitalize="none"
              autoCorrect="off"
            />
          </div>
          <div className="code-panel">
            <div className="code-panel-head">
              <span className="badge good">Preview</span>
              <span className="grow" />
              <button className="mini-btn" onClick={() => setRunCode(code)}>
                <Play size={12} /> Run
              </button>
            </div>
            <iframe className="code-preview-frame" title="Code preview" srcDoc={runCode} sandbox="allow-scripts allow-forms allow-modals" />
          </div>
        </div>
      </div>
    </div>
  );
}
