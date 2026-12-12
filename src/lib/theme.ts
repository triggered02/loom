import { THEMES, type Settings } from '@shared/types';

let themeTimer: number | undefined;

export function applyTheme(settings: Settings): void {
  const root = document.documentElement;
  root.dataset.theme = settings.theme;
  root.dataset.bubble = settings.bubbleStyle;
  root.dataset.density = settings.density;
  root.style.setProperty('--accent', settings.accent);
  root.style.setProperty('--chat-font-size', `${settings.fontSize}px`);
  const theme = THEMES.find((t) => t.id === settings.theme) ?? THEMES[0];
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute('content', theme.swatch[0]);
  root.style.colorScheme = theme.dark ? 'dark' : 'light';
  root.classList.add('theme-anim');
  window.clearTimeout(themeTimer);
  themeTimer = window.setTimeout(() => root.classList.remove('theme-anim'), 360);
}

export function isDarkTheme(theme: string): boolean {
  return THEMES.find((t) => t.id === theme)?.dark ?? true;
}
