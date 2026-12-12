import { describe, expect, it } from 'vitest';
import { ACCENTS, DEFAULT_SETTINGS, THEMES } from '../shared/types';

describe('app defaults', () => {
  it('starts on the Claude dark skin with the warm accent', () => {
    expect(DEFAULT_SETTINGS.theme).toBe('claude-dark');
    expect(DEFAULT_SETTINGS.accent).toBe('#d97757');
    expect(DEFAULT_SETTINGS.autoSkills).toBe(true);
    expect(DEFAULT_SETTINGS.contextMode).toBe('summarize');
  });

  it('ships six distinct skins and eight accents', () => {
    expect(new Set(THEMES.map((theme) => theme.id)).size).toBe(THEMES.length);
    expect(THEMES).toHaveLength(6);
    expect(new Set(ACCENTS).size).toBe(ACCENTS.length);
    expect(ACCENTS).toHaveLength(8);
  });

  it('keeps a sensible context budget', () => {
    expect(DEFAULT_SETTINGS.contextBudget).toBeGreaterThan(0.4);
    expect(DEFAULT_SETTINGS.contextBudget).toBeLessThan(0.9);
    expect(DEFAULT_SETTINGS.maxOutputTokens).toBeGreaterThanOrEqual(512);
  });
});
