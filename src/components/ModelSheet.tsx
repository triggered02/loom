import { useNavigate } from 'react-router-dom';
import { Check, ChevronRight, Cpu, Settings2, Sparkles, X } from 'lucide-react';
import { useApp, contextWindowFor } from '@/state/AppContext';
import { prettyModel } from '@/state/AppContext';

interface ModelSheetProps {
  open: boolean;
  onClose: () => void;
  onSelect?: (providerId: string, model: string) => void;
  currentProviderId?: string;
  currentModel?: string;
}

export function ModelSheet({ open, onClose, onSelect, currentProviderId, currentModel }: ModelSheetProps) {
  const { providers, selectedProviderId, selectedModel, setSelectedModel, settings } = useApp();
  const navigate = useNavigate();
  if (!open) return null;
  const activeProvider = currentProviderId || selectedProviderId;
  const activeModel = currentModel || selectedModel;

  function choose(providerId: string, model: string) {
    setSelectedModel(providerId, model);
    onSelect?.(providerId, model);
    onClose();
  }

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div className="sheet" onClick={(event) => event.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="sheet-header">
          <div className="grow">
            <h2>Model</h2>
            <div className="sub">The model and provider for this conversation</div>
          </div>
          <button className="header-btn ghost" onClick={onClose} aria-label="Close">
            <X size={18} />
          </button>
        </div>
        <div className="sheet-body">
          {providers.map((provider) => {
            const models = provider.models.length ? provider.models : provider.defaultModel ? [provider.defaultModel] : [];
            if (!models.length) return null;
            return (
              <div key={provider.id} style={{ marginBottom: 18 }}>
                <div className="sidebar-label" style={{ margin: '4px 6px 6px' }}>
                  {provider.name}
                  {provider.builtin ? ' · demo' : ''}
                </div>
                <div className="sheet-list">
                  {models.map((model) => {
                    const selected = provider.id === activeProvider && model === activeModel;
                    return (
                      <button
                        key={model}
                        className={`sheet-item ${selected ? 'selected' : ''}`}
                        onClick={() => choose(provider.id, model)}
                      >
                        <div className="row-icon" style={{ width: 34, height: 34, borderRadius: 10, background: 'var(--panel-2)', display: 'grid', placeItems: 'center' }}>
                          {provider.kind === 'demo' ? <Sparkles size={16} /> : <Cpu size={16} />}
                        </div>
                        <div className="meta">
                          <strong>{prettyModel(model)}</strong>
                          <span>
                            {provider.name} · {Math.round(contextWindowFor(model) / 1000)}k context
                          </span>
                        </div>
                        {selected && <Check size={17} className="check" />}
                      </button>
                    );
                  })}
                </div>
              </div>
            );
          })}

          <button
            className="sheet-item"
            onClick={() => {
              onClose();
              navigate('/settings/providers');
            }}
          >
            <div className="row-icon" style={{ width: 34, height: 34, borderRadius: 10, background: 'var(--panel-2)', display: 'grid', placeItems: 'center' }}>
              <Settings2 size={16} />
            </div>
            <div className="meta">
              <strong>Manage providers</strong>
              <span>Add OpenAI, Anthropic, Gemini, Ollama, OpenRouter, or any compatible API</span>
            </div>
            <ChevronRight size={16} style={{ color: 'var(--muted-2)' }} />
          </button>

          {settings.autoSkills && (
            <div className="demo-note" style={{ margin: '16px 2px 0' }}>
              <Sparkles size={15} />
              <div>
                Auto-skills are on. Claude can load Chemistry, Math, Physics, Coding, Writing or Research
                when the task calls for it.
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
