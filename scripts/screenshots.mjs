import fs from 'node:fs';
import path from 'node:path';
import { chromium } from 'playwright';

const BASE = process.env.SCREENSHOT_BASE || 'http://127.0.0.1:8787';
const OUT = path.resolve('docs/screenshots');
const VIDEO = path.resolve('docs/video');
fs.mkdirSync(OUT, { recursive: true });
fs.mkdirSync(VIDEO, { recursive: true });

async function api(pathname, init) {
  const response = await fetch(`${BASE}${pathname}`, init);
  if (!response.ok) throw new Error(`${pathname}: ${response.status}`);
  return response.json();
}

async function ensureArtifact() {
  const existing = await api('/api/artifacts');
  if (existing.length) return;
  const conversation = await api('/api/conversations', {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ title: 'Artifact demo', providerId: 'demo', model: 'pocket-demo' }),
  });
  const response = await fetch(`${BASE}/api/conversations/${conversation.id}/messages`, {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({
      content: 'Build me a tiny landing page artifact for a coffee subscription.',
      providerId: 'demo',
      model: 'pocket-demo',
    }),
  });
  await response.text();
  await api(`/api/conversations/${conversation.id}`, { method: 'DELETE' });
}

async function main() {
  const bootstrap = await api('/api/bootstrap');
  const chemistry =
    bootstrap.conversations.find((c) => c.title === 'Chemistry skill') || bootstrap.conversations[0];
  if (!chemistry) throw new Error('No conversations to screenshot');
  await ensureArtifactSafe();

  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext({
    viewport: { width: 390, height: 844 },
    deviceScaleFactor: 3,
    isMobile: true,
    hasTouch: true,
    colorScheme: 'dark',
  });
  const page = await context.newPage();
  const errors = [];
  page.on('console', (message) => {
    if (message.type() === 'error') errors.push(message.text());
  });
  page.on('pageerror', (error) => errors.push(`PAGE ${error.message}`));

  await page.goto(`${BASE}/#/c/${chemistry.id}`, { waitUntil: 'networkidle' });
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(900);
  await page.evaluate(() => {
    const el = document.querySelector('.chat-scroll');
    if (el) el.scrollTop = 0;
  });
  await page.waitForTimeout(350);
  await page.screenshot({ path: path.join(OUT, 'chat.png') });

  await page.click('button[aria-label="Menu"]');
  await page.waitForTimeout(700);
  await page.screenshot({ path: path.join(OUT, 'drawer.png') });

  for (const [route, name] of [
    ['#/settings', 'settings'],
    ['#/settings/appearance', 'appearance'],
    ['#/settings/providers', 'providers'],
    ['#/settings/skills', 'skills'],
    ['#/artifacts', 'artifacts'],
    ['#/code', 'code'],
  ]) {
    await page.goto(`${BASE}/${route}`, { waitUntil: 'networkidle' });
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(500);
    await page.screenshot({ path: path.join(OUT, `${name}.png`) });
  }

  console.log('screenshots written to', OUT);
  if (errors.length) console.log('browser errors:', errors.slice(0, 10));
  await context.close();
  await browser.close();

  // A short motion reel for the drawer, chat, and theme switch.
  const videoBrowser = await chromium.launch({ headless: true });
  const videoContext = await videoBrowser.newContext({
    viewport: { width: 390, height: 844 },
    deviceScaleFactor: 1,
    isMobile: true,
    hasTouch: true,
    colorScheme: 'dark',
    recordVideo: { dir: VIDEO, size: { width: 390, height: 844 } },
  });
  const videoPage = await videoContext.newPage();
  await videoPage.goto(`${BASE}/#/c/${chemistry.id}`, { waitUntil: 'networkidle' });
  await videoPage.waitForTimeout(900);
  await videoPage.click('button[aria-label="Menu"]');
  await videoPage.waitForTimeout(1100);
  await videoPage.locator('.drawer .recent-item').first().click();
  await videoPage.waitForTimeout(900);
  await videoPage.locator('.composer-input').fill('Explain the common-ion effect in one clean paragraph.');
  await videoPage.waitForTimeout(400);
  await videoPage.click('button[aria-label="Send"]');
  await videoPage.waitForTimeout(2600);
  await videoPage.goto(`${BASE}/#/settings/appearance`, { waitUntil: 'networkidle' });
  await videoPage.waitForTimeout(700);
  await videoPage.locator('.theme-card', { hasText: 'Claude Light' }).click();
  await videoPage.waitForTimeout(1200);
  await videoPage.locator('.theme-card', { hasText: 'Claude Dark' }).click();
  await videoPage.waitForTimeout(1000);
  const video = videoPage.video();
  await videoPage.close();
  const videoPath = video ? await video.path() : null;
  await videoContext.close();
  await videoBrowser.close();
  if (videoPath) {
    const target = path.join(VIDEO, 'pocket-claude-demo.webm');
    fs.copyFileSync(videoPath, target);
    console.log('video written to', target);
  }
}

async function ensureArtifactSafe() {
  try {
    await ensureArtifact();
  } catch (error) {
    console.log('artifact seed skipped:', error.message);
  }
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
