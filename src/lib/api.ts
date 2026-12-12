import type {
  Artifact,
  Attachment,
  Bootstrap,
  ChatRequest,
  ConversationDetail,
  ConversationSummary,
  Memory,
  Project,
  ProviderInput,
  ProviderPublic,
  SSEEvent,
  SearchHit,
  Settings,
  Skill,
} from '@shared/types';

type SkillPayload = Partial<Omit<Skill, 'triggers'>> & { triggers?: string | string[] };

const SERVER_KEY = 'pocket.server';
const TOKEN_KEY = 'pocket.token';

export class ApiError extends Error {
  status: number;
  detail?: string;
  constructor(message: string, status = 0, detail?: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.detail = detail;
  }
}

export function isNativeShell(): boolean {
  return (
    location.protocol === 'file:' ||
    location.hostname === 'appassets.androidplatform.net' ||
    navigator.userAgent.includes('PocketClaude')
  );
}

export function defaultServerUrl(): string {
  if (isNativeShell()) return 'http://127.0.0.1:8787';
  return '';
}

export function getServerUrl(): string {
  return (localStorage.getItem(SERVER_KEY) ?? defaultServerUrl()).replace(/\/+$/, '');
}

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) ?? '';
}

export function setConnection(server: string, token: string): void {
  localStorage.setItem(SERVER_KEY, server.replace(/\/+$/, ''));
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY);
}

class ApiClient {
  get base(): string {
    return getServerUrl();
  }

  get token(): string {
    return getToken();
  }

  url(path: string): string {
    if (/^https?:\/\//.test(path)) return path;
    return `${this.base}${path}`;
  }

  assetUrl(path?: string): string {
    if (!path) return '';
    if (/^(https?:|data:|blob:)/.test(path)) return path;
    return `${this.base}${path}`;
  }

  private headers(json = false): HeadersInit {
    const headers: Record<string, string> = {};
    if (json) headers['Content-Type'] = 'application/json';
    if (this.token) headers.Authorization = `Bearer ${this.token}`;
    return headers;
  }

  async request<T>(path: string, init: RequestInit = {}): Promise<T> {
    let response: Response;
    try {
      response = await fetch(this.url(path), {
        ...init,
        headers: { ...this.headers(Boolean(init.body) && !(init.body instanceof FormData)), ...(init.headers || {}) },
      });
    } catch {
      throw new ApiError(
        this.base
          ? `Can't reach ${this.base}. Is the Pocket server running?`
          : "Can't reach the server. Is it running?",
        0,
      );
    }
    if (!response.ok) {
      let message = `Request failed (${response.status})`;
      let detail: string | undefined;
      try {
        const body = (await response.json()) as { error?: string; detail?: string };
        message = body.error || message;
        detail = body.detail;
      } catch {
        // ignore
      }
      throw new ApiError(message, response.status, detail);
    }
    if (response.status === 204) return undefined as T;
    return (await response.json()) as T;
  }

  health(): Promise<{ ok: boolean; version: string; demoOnly: boolean }> {
    return this.request('/api/health');
  }

  async pair(code: string): Promise<string> {
    const result = await this.request<{ token: string }>('/api/pair', {
      method: 'POST',
      body: JSON.stringify({ code }),
    });
    localStorage.setItem(TOKEN_KEY, result.token);
    return result.token;
  }

  bootstrap(): Promise<Bootstrap> {
    return this.request('/api/bootstrap');
  }

  conversations(includeArchived = false): Promise<ConversationSummary[]> {
    return this.request(`/api/conversations${includeArchived ? '?includeArchived=1' : ''}`);
  }

  conversation(id: string): Promise<ConversationDetail> {
    return this.request(`/api/conversations/${id}`);
  }

  createConversation(input: Partial<Pick<ConversationDetail, 'title' | 'providerId' | 'model' | 'projectId'>> = {}): Promise<ConversationDetail> {
    return this.request('/api/conversations', {
      method: 'POST',
      body: JSON.stringify(input),
    });
  }

  updateConversation(
    id: string,
    patch: Partial<Pick<ConversationDetail, 'title' | 'providerId' | 'model' | 'projectId' | 'pinned' | 'archived'>> & { clearProject?: boolean },
  ): Promise<ConversationDetail> {
    return this.request(`/api/conversations/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    });
  }

  deleteConversation(id: string): Promise<{ ok: boolean }> {
    return this.request(`/api/conversations/${id}`, { method: 'DELETE' });
  }

  compactConversation(id: string): Promise<{ summary: string; conversation: ConversationDetail }> {
    return this.request(`/api/conversations/${id}/compact`, { method: 'POST' });
  }

  generateTitle(id: string): Promise<{ title: string }> {
    return this.request(`/api/conversations/${id}/title`, { method: 'POST' });
  }

  search(q: string): Promise<SearchHit[]> {
    return this.request(`/api/search?q=${encodeURIComponent(q)}`);
  }

  providers(): Promise<ProviderPublic[]> {
    return this.request('/api/providers');
  }

  createProvider(input: ProviderInput): Promise<ProviderPublic> {
    return this.request('/api/providers', {
      method: 'POST',
      body: JSON.stringify(input),
    });
  }

  updateProvider(id: string, input: ProviderInput): Promise<ProviderPublic> {
    return this.request(`/api/providers/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(input),
    });
  }

  deleteProvider(id: string): Promise<{ ok: boolean }> {
    return this.request(`/api/providers/${id}`, { method: 'DELETE' });
  }

  testProvider(id: string, model?: string): Promise<{ ok: boolean; message: string; latencyMs: number; model: string }> {
    return this.request(`/api/providers/${id}/test`, {
      method: 'POST',
      body: JSON.stringify({ model }),
    });
  }

  providerModels(id: string): Promise<{ models: string[] }> {
    return this.request(`/api/providers/${id}/models`);
  }

  skills(): Promise<Skill[]> {
    return this.request('/api/skills');
  }

  createSkill(input: SkillPayload): Promise<Skill> {
    return this.request('/api/skills', {
      method: 'POST',
      body: JSON.stringify(input),
    });
  }

  updateSkill(name: string, patch: SkillPayload): Promise<unknown> {
    return this.request(`/api/skills/${encodeURIComponent(name)}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    });
  }

  deleteSkill(name: string): Promise<{ ok: boolean }> {
    return this.request(`/api/skills/${encodeURIComponent(name)}`, { method: 'DELETE' });
  }

  updateSettings(patch: Partial<Settings>): Promise<Settings> {
    return this.request('/api/settings', {
      method: 'PATCH',
      body: JSON.stringify(patch),
    });
  }

  projects(): Promise<Project[]> {
    return this.request('/api/projects');
  }

  createProject(input: Pick<Project, 'name' | 'emoji' | 'instructions'>): Promise<Project> {
    return this.request('/api/projects', {
      method: 'POST',
      body: JSON.stringify(input),
    });
  }

  updateProject(id: string, patch: Partial<Pick<Project, 'name' | 'emoji' | 'instructions'>>): Promise<Project> {
    return this.request(`/api/projects/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    });
  }

  deleteProject(id: string): Promise<{ ok: boolean }> {
    return this.request(`/api/projects/${id}`, { method: 'DELETE' });
  }

  artifacts(): Promise<Artifact[]> {
    return this.request('/api/artifacts');
  }

  deleteArtifact(id: string): Promise<{ ok: boolean }> {
    return this.request(`/api/artifacts/${id}`, { method: 'DELETE' });
  }

  memories(): Promise<Memory[]> {
    return this.request('/api/memories');
  }

  createMemory(text: string): Promise<Memory> {
    return this.request('/api/memories', {
      method: 'POST',
      body: JSON.stringify({ text }),
    });
  }

  deleteMemory(id: string): Promise<{ ok: boolean }> {
    return this.request(`/api/memories/${id}`, { method: 'DELETE' });
  }

  async upload(file: File): Promise<Attachment> {
    const form = new FormData();
    form.append('file', file);
    return this.request('/api/files', { method: 'POST', body: form });
  }

  exportData(): Promise<unknown> {
    return this.request('/api/export');
  }

  reset(): Promise<{ ok: boolean }> {
    return this.request('/api/reset', { method: 'POST' });
  }

  removeSamples(): Promise<{ removed: number }> {
    return this.request('/api/samples', { method: 'DELETE' });
  }

  async *streamMessage(id: string, body: ChatRequest, signal: AbortSignal): AsyncGenerator<SSEEvent> {
    let response: Response;
    try {
      response = await fetch(this.url(`/api/conversations/${id}/messages`), {
        method: 'POST',
        headers: { ...this.headers(true) },
        body: JSON.stringify(body),
        signal,
      });
    } catch (err) {
      if ((err as Error).name === 'AbortError') return;
      throw new ApiError('Lost connection to the server.');
    }
    if (!response.ok) {
      let message = `Request failed (${response.status})`;
      let detail: string | undefined;
      try {
        const parsed = (await response.json()) as { error?: string; detail?: string };
        message = parsed.error || message;
        detail = parsed.detail;
      } catch {
        // ignore
      }
      throw new ApiError(message, response.status, detail);
    }
    if (!response.body) throw new ApiError('The server returned an empty stream.');
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    try {
      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n');
        let index = buffer.indexOf('\n\n');
        while (index !== -1) {
          const block = buffer.slice(0, index);
          buffer = buffer.slice(index + 2);
          const data = block
            .split('\n')
            .filter((line) => line.startsWith('data:'))
            .map((line) => line.slice(5).trimStart())
            .join('\n');
          if (data) {
            try {
              yield JSON.parse(data) as SSEEvent;
            } catch {
              // ignore malformed frame
            }
          }
          index = buffer.indexOf('\n\n');
        }
      }
    } finally {
      reader.releaseLock();
    }
  }
}


export const api = new ApiClient();
