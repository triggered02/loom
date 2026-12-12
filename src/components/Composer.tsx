import { useEffect, useRef, useState } from 'react';
import {
  ArrowUp,
  AudioLines,
  ChevronDown,
  FileText,
  ImagePlus,
  Loader2,
  Mic,
  Plus,
  Square,
  X,
} from 'lucide-react';
import type { Attachment } from '@shared/types';
import { api } from '@/lib/api';
import { useApp } from '@/state/AppContext';

interface ComposerProps {
  onSend: (content: string, attachments: Attachment[]) => void | Promise<void>;
  streaming: boolean;
  onStop: () => void;
  disabled?: boolean;
  placeholder?: string;
  onOpenModel: () => void;
}

export function Composer({
  onSend,
  streaming,
  onStop,
  disabled,
  placeholder = 'Ask Claude',
  onOpenModel,
}: ComposerProps) {
  const { settings, activeModelLabel, showToast } = useApp();
  const [text, setText] = useState('');
  const [attachments, setAttachments] = useState<Attachment[]>([]);
  const [uploading, setUploading] = useState(0);
  const [listening, setListening] = useState(false);
  const [dragging, setDragging] = useState(false);
  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const fileRef = useRef<HTMLInputElement>(null);
  const recognitionRef = useRef<any>(null);

  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = '0px';
    el.style.height = `${Math.min(el.scrollHeight, 148)}px`;
  }, [text]);

  useEffect(() => {
    return () => {
      recognitionRef.current?.stop?.();
    };
  }, []);

  async function uploadFiles(files: FileList | File[]) {
    const list = Array.from(files).slice(0, 4 - attachments.length);
    if (!list.length) return;
    setUploading((n) => n + list.length);
    for (const file of list) {
      if (file.size > 12 * 1024 * 1024) {
        showToast(`${file.name} is larger than 12 MB`, 'error');
        setUploading((n) => n - 1);
        continue;
      }
      try {
        const attachment = await api.upload(file);
        setAttachments((current) => [...current, attachment].slice(0, 4));
      } catch (err) {
        showToast(err instanceof Error ? err.message : 'Upload failed', 'error');
      } finally {
        setUploading((n) => n - 1);
      }
    }
  }

  function submit() {
    if (streaming || disabled) return;
    const content = text.trim();
    if (!content && attachments.length === 0) return;
    if (settings.haptics && navigator.vibrate) navigator.vibrate(8);
    void onSend(content, attachments);
    setText('');
    setAttachments([]);
    if (textareaRef.current) textareaRef.current.style.height = '40px';
  }

  function toggleVoice() {
    if (listening) {
      recognitionRef.current?.stop?.();
      setListening(false);
      return;
    }
    const Recognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!Recognition) {
      showToast('Voice input is not available in this WebView. Use the keyboard mic.', 'info');
      return;
    }
    const recognition = new Recognition();
    recognition.lang = navigator.language || 'en-US';
    recognition.interimResults = true;
    recognition.continuous = false;
    recognition.onresult = (event: any) => {
      let transcript = '';
      for (let i = event.resultIndex; i < event.results.length; i++) {
        transcript += event.results[i][0].transcript;
      }
      setText((current) => `${current}${transcript}`.trimStart());
    };
    recognition.onerror = () => setListening(false);
    recognition.onend = () => setListening(false);
    recognitionRef.current = recognition;
    recognition.start();
    setListening(true);
  }

  const canSend = (text.trim().length > 0 || attachments.length > 0) && !disabled;

  return (
    <div className="composer-wrap">
      {settings.showModelChip && (
        <div className="composer-center">
          <button className="model-chip" onClick={onOpenModel}>
            <span className="model-dot" />
            {activeModelLabel}
            <ChevronDown size={11} className="chev" />
          </button>
        </div>
      )}
      <div
        className="composer-box"
        onDragOver={(event) => {
          event.preventDefault();
          setDragging(true);
        }}
        onDragLeave={() => setDragging(false)}
        onDrop={(event) => {
          event.preventDefault();
          setDragging(false);
          if (event.dataTransfer.files.length) void uploadFiles(event.dataTransfer.files);
        }}
        style={dragging ? { borderColor: 'var(--accent)' } : undefined}
      >
        {attachments.length > 0 && (
          <div className="composer-attachments">
            {attachments.map((attachment) => (
              <div key={attachment.id} className={`attach-preview ${attachment.kind === 'image' ? '' : 'file'}`}>
                {attachment.kind === 'image' ? (
                  <img src={api.assetUrl(attachment.url)} alt={attachment.name} />
                ) : (
                  <>
                    <FileText size={16} />
                    <span className="truncate">{attachment.name}</span>
                  </>
                )}
                <button
                  className="remove"
                  aria-label="Remove attachment"
                  onClick={() => setAttachments((current) => current.filter((a) => a.id !== attachment.id))}
                >
                  <X size={11} />
                </button>
              </div>
            ))}
          </div>
        )}

        <div className="composer-row">
          <button className="plus-btn" aria-label="Add attachment" onClick={() => fileRef.current?.click()}>
            {uploading > 0 ? <Loader2 size={18} className="spin" /> : <Plus size={21} />}
          </button>
          <input
            ref={fileRef}
            type="file"
            accept="image/png,image/jpeg,image/webp,image/gif,text/*,.md,.json,.csv"
            multiple
            hidden
            onChange={(event) => {
              if (event.target.files) void uploadFiles(event.target.files);
              event.target.value = '';
            }}
          />
          <textarea
            ref={textareaRef}
            className="composer-input"
            value={text}
            rows={1}
            placeholder={placeholder}
            onChange={(event) => setText(event.target.value)}
            onPaste={(event) => {
              const files = Array.from(event.clipboardData.files || []);
              if (files.length) {
                event.preventDefault();
                void uploadFiles(files);
              }
            }}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && !event.shiftKey && settings.sendOnEnter && !event.nativeEvent.isComposing) {
                event.preventDefault();
                submit();
              }
            }}
          />
          <button
            className="mic-btn"
            aria-label={listening ? 'Stop voice input' : 'Voice input'}
            onClick={toggleVoice}
          >
            {listening ? <AudioLines size={19} /> : <Mic size={19} />}
          </button>
          {streaming ? (
            <button className="send-btn stop" aria-label="Stop generating" onClick={onStop}>
              <Square size={14} fill="currentColor" />
            </button>
          ) : canSend ? (
            <button className="send-btn" aria-label="Send" onClick={submit}>
              <ArrowUp size={20} strokeWidth={2.3} />
            </button>
          ) : (
            <button
              className={`voice-btn ${listening ? 'listening' : ''}`}
              aria-label="Voice mode"
              onClick={toggleVoice}
            >
              <AudioLines size={21} />
            </button>
          )}
        </div>
      </div>
      <div className="composer-hint">
        {uploading > 0
          ? 'Uploading attachment…'
          : attachments.some((a) => a.kind === 'image')
            ? 'Images are sent to the selected vision-capable model.'
            : ''}
      </div>
    </div>
  );
}
