export type ProviderKind = 'openai' | 'anthropic' | 'gemini' | 'demo';

export interface ProviderPublic {
  id: string;
  name: string;
  kind: ProviderKind;
  baseUrl: string;
  models: string[];
  defaultModel: string;
  hasKey: boolean;
  keyHint: string;
  headers: Record<string, string>;
  createdAt: string;
  updatedAt: string;
  builtin?: boolean;
}

export interface ProviderInput {
  name: string;
  kind: ProviderKind;
  baseUrl: string;
  apiKey?: string;
  models?: string[];
  defaultModel?: string;
  headers?: Record<string, string>;
}

export type ThemeId =
  | 'claude-dark'
  | 'claude-light'
  | 'oled'
  | 'midnight'
  | 'sepia'
  | 'rose';

export interface Settings {
  theme: ThemeId;
  accent: string;
  fontSize: number;
  density: 'comfortable' | 'compact';
  bubbleStyle: 'claude' | 'soft' | 'minimal';
  showThinking: boolean;
  autoSkills: boolean;
  autoTitle: boolean;
  contextMode: 'summarize' | 'trim';
  contextBudget: number;
  maxOutputTokens: number;
  temperature: number;
  systemPrompt: string;
  userName: string;
  defaultProviderId: string;
  defaultModel: string;
  sendOnEnter: boolean;
  showModelChip: boolean;
  demoNoticeDismissed: boolean;
  haptics: boolean;
}

export interface ConversationSummary {
  id: string;
  title: string;
  providerId: string;
  model: string;
  projectId?: string;
  pinned: boolean;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
  messageCount: number;
  lastMessagePreview?: string;
  isSample?: boolean;
}

export interface Attachment {
  id: string;
  name: string;
  mime: string;
  size: number;
  url: string;
  kind: 'image' | 'text';
  text?: string;
  width?: number;
  height?: number;
}

export interface ToolCall {
  id: string;
  name: string;
  args: Record<string, unknown>;
}

export interface ToolResult {
  id: string;
  name: string;
  ok: boolean;
  summary: string;
  detail?: string;
}

export interface MessageStep {
  id: string;
  type: 'skill' | 'tool' | 'thinking' | 'compaction';
  name?: string;
  label: string;
  detail?: string;
  status: 'running' | 'done' | 'error';
}

export interface ChatMessage {
  id: string;
  role: 'user' | 'assistant' | 'system';
  content: string;
  attachments?: Attachment[];
  thinking?: string;
  toolCalls?: ToolCall[];
  toolResults?: ToolResult[];
  steps?: MessageStep[];
  usage?: { inputTokens?: number; outputTokens?: number };
  providerId?: string;
  model?: string;
  createdAt: string;
  stopped?: boolean;
  error?: string;
  artifactIds?: string[];
  context?: { estimatedTokens: number; budget: number; percent: number };
}

export interface ConversationDetail extends ConversationSummary {
  messages: ChatMessage[];
  summary?: string;
  summaryThrough?: string;
  compactedAt?: string;
  project?: Project;
}

export interface Skill {
  name: string;
  title: string;
  description: string;
  triggers: string[];
  instructions: string;
  builtin: boolean;
  enabled: boolean;
  icon?: string;
}

export interface Project {
  id: string;
  name: string;
  emoji: string;
  instructions: string;
  createdAt: string;
  updatedAt: string;
}

export interface Artifact {
  id: string;
  conversationId?: string;
  title: string;
  language: string;
  content: string;
  createdAt: string;
}

export interface Memory {
  id: string;
  text: string;
  createdAt: string;
}

export interface Usage {
  inputTokens: number;
  outputTokens: number;
  requests: number;
}

export interface ServerInfo {
  version: string;
  lanUrl?: string;
  authRequired: boolean;
  demoOnly: boolean;
  uptimeSeconds: number;
}

export interface Bootstrap {
  settings: Settings;
  providers: ProviderPublic[];
  conversations: ConversationSummary[];
  skills: Skill[];
  projects: Project[];
  artifacts: Artifact[];
  memories: Memory[];
  usage: Usage;
  server: ServerInfo;
}

export interface ModelOption {
  providerId: string;
  providerName: string;
  id: string;
  contextWindow: number;
}

export type SSEEvent =
  | { type: 'start'; providerId: string; model: string; userMessage: ChatMessage }
  | { type: 'thinking_delta'; text: string }
  | { type: 'delta'; text: string }
  | { type: 'tool_start'; id: string; name: string; label: string }
  | { type: 'tool_end'; id: string; name: string; ok: boolean; summary: string; detail?: string }
  | { type: 'skill'; name: string; title: string; description?: string }
  | { type: 'artifact'; artifact: Artifact }
  | { type: 'usage'; inputTokens?: number; outputTokens?: number }
  | { type: 'title'; title: string }
  | { type: 'context'; estimatedTokens: number; budget: number; percent: number }
  | { type: 'compacting' }
  | { type: 'done'; message: ChatMessage; conversation: ConversationSummary }
  | { type: 'error'; message: string };

export interface ChatRequest {
  content: string;
  attachments?: Attachment[];
  providerId?: string;
  model?: string;
  projectId?: string;
  regenerate?: boolean;
  skillIds?: string[];
}

export interface SearchHit {
  conversationId: string;
  title: string;
  snippet: string;
  role: string;
  updatedAt: string;
}

export const DEFAULT_SETTINGS: Settings = {
  theme: 'claude-dark',
  accent: '#d97757',
  fontSize: 17,
  density: 'comfortable',
  bubbleStyle: 'claude',
  showThinking: true,
  autoSkills: true,
  autoTitle: true,
  contextMode: 'summarize',
  contextBudget: 0.68,
  maxOutputTokens: 2048,
  temperature: 0.7,
  systemPrompt: '',
  userName: '',
  defaultProviderId: 'demo',
  defaultModel: 'pocket-demo',
  sendOnEnter: false,
  showModelChip: true,
  demoNoticeDismissed: false,
  haptics: true,
};

export const THEMES: Array<{
  id: ThemeId;
  name: string;
  description: string;
  swatch: string[];
  dark: boolean;
}> = [
  {
    id: 'claude-dark',
    name: 'Claude Dark',
    description: 'Warm graphite, the original',
    swatch: ['#1f1f1e', '#2b2b29', '#f0eee7', '#d97757'],
    dark: true,
  },
  {
    id: 'claude-light',
    name: 'Claude Light',
    description: 'Paper, ink and terracotta',
    swatch: ['#faf9f5', '#ffffff', '#1f1e1b', '#c96442'],
    dark: false,
  },
  {
    id: 'oled',
    name: 'True Black',
    description: 'OLED-friendly pure black',
    swatch: ['#000000', '#111110', '#f4f2ec', '#e08a68'],
    dark: true,
  },
  {
    id: 'midnight',
    name: 'Midnight',
    description: 'Deep blue, cool accent',
    swatch: ['#0d1320', '#172033', '#e8eefc', '#7aa2f7'],
    dark: true,
  },
  {
    id: 'sepia',
    name: 'Sepia',
    description: 'Warm reading mode',
    swatch: ['#f3ead7', '#fbf5e7', '#3a2f24', '#a35d2a'],
    dark: false,
  },
  {
    id: 'rose',
    name: 'Rosewood',
    description: 'Muted plum and blush',
    swatch: ['#1c1416', '#2a1d21', '#f6e9e8', '#e58a9a'],
    dark: true,
  },
];

export const ACCENTS = [
  '#d97757',
  '#c96442',
  '#e0a458',
  '#7aa2f7',
  '#8fbc8f',
  '#b48cf2',
  '#e58a9a',
  '#d6d3c8',
];
