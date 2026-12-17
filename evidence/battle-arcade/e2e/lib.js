// 메뉴 배틀 아케이드 E2E 도우미: 사람마다 브라우저 컨텍스트 하나.
const { chromium } = require('playwright');
const fs = require('fs');
const BASE = process.env.BASE || 'http://localhost:18097';
const OUT = process.env.OUT || require('path').join(__dirname, 'shots');
fs.mkdirSync(OUT, { recursive: true });

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const log = (...a) => console.log(new Date().toISOString().slice(11, 19), ...a);
const errors = [];

async function launch() { return chromium.launch(); }

async function player(browser, name, { width = 390, height = 844, lang = 'ko', reduced = false } = {}) {
  const ctx = await browser.newContext({ viewport: { width, height }, deviceScaleFactor: 2, reducedMotion: reduced ? 'reduce' : 'no-preference' });
  const page = await ctx.newPage();
  page.on('pageerror', (e) => { errors.push(name + ': ' + e.message); log('PAGEERROR', name, e.message); });
  page.on('console', (m) => { if (m.type() === 'error' && !/Failed to load resource/.test(m.text())) { errors.push(name + ': ' + m.text()); log('CONSOLE', name, m.text()); } });
  if (lang === 'en') await page.goto(BASE + '/?lang=en');
  return { name, ctx, page, lang };
}

async function shot(p, file, { full = false } = {}) {
  await p.page.waitForTimeout(450);
  await p.page.screenshot({ path: OUT + '/' + file + '.png', fullPage: full });
  log('shot', file);
}

async function state(p, code) {
  return p.page.evaluate(async (c) => (await Api.get('/api/duels/' + c)).data, code);
}
async function api(p, method, path, body) {
  return p.page.evaluate(async ([m, u, b]) => {
    try { return { ok: true, data: (await Api[m](u, b)).data }; } catch (e) { return { ok: false, status: e.status, code: e.code, message: e.message }; }
  }, [method, path, body]);
}

async function createRoom(host, nickname, { shots } = {}) {
  await host.page.goto(BASE + '/duels');
  if (shots) await shot(host, shots + 'title');
  await host.page.click('#play-btn');
  await host.page.waitForSelector('#step-mode:not([hidden])');
  if (shots) await shot(host, shots + 'mode');
  await host.page.click('#mode-create');
  await host.page.waitForSelector('#step-ready:not([hidden])');
  if (!(await host.page.isVisible('#nickname'))) await host.page.click('#name-change');
  await host.page.fill('#nickname', nickname);
  if (shots) await shot(host, shots + 'ready');
  await host.page.click('#create-form button[type=submit]');
  await host.page.waitForURL(/\/duels\/[A-Z0-9]+/);
  await host.page.waitForSelector('#lobby-view:not([hidden])');
  return host.page.url().split('/duels/')[1].split(/[?#]/)[0];
}

async function join(p, code, nickname, { shots } = {}) {
  await p.page.goto(BASE + '/duels/' + code);
  await p.page.waitForSelector('#join-view:not([hidden]), #gone-view:not([hidden])');
  if (shots) await shot(p, shots);
  if (await p.page.isVisible('#gone-view')) return false;
  if (!(await p.page.isVisible('#join-nickname'))) await p.page.click('#join-change');
  await p.page.fill('#join-nickname', nickname);
  await p.page.click('#join-form button[type=submit]');
  await p.page.waitForSelector('#lobby-view:not([hidden]), #gone-view:not([hidden]), #join-error:not([hidden])');
  return p.page.isVisible('#lobby-view');
}

// 상점에서 인기 메뉴 이름으로 고르기
async function pickQuick(p, name) {
  await p.page.click('#add-open');
  await p.page.waitForSelector('#shop-view:not([hidden])');
  await p.page.locator('#quick-shelf .item, #room-shelf .item').filter({ hasText: name }).first().click();
  await p.page.waitForSelector('#lobby-view:not([hidden])');
}
async function pickDirect(p, name) {
  await p.page.click('#add-open');
  await p.page.waitForSelector('#shop-view:not([hidden])');
  await p.page.fill('#add-name', name);
  await p.page.waitForSelector('#direct-box:not([hidden])');
  await p.page.click('#add-submit');
  await p.page.waitForSelector('#lobby-view:not([hidden])');
}

async function phase(p, code) { return (await state(p, code)).phase; }
async function waitPhase(p, code, phases, timeout = 60000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    const s = await state(p, code);
    if (phases.includes(s.phase)) return s;
    await sleep(250);
  }
  throw new Error('phase timeout ' + phases);
}

// 화면에서 실제로 하는 플레이. how: 'good' | 'early'(반응속도 일찍) | 'none'(아무것도 안 함)
async function play(p, game, how = 'good', capture) {
  const pg = p.page;
  await pg.waitForSelector('#play-area .play, #play-area > *:not(.countdown)', { timeout: 20000 }).catch(() => {});
  if (game === 'FIVE_SECONDS') {
    await pg.waitForSelector('.g-stop', { timeout: 20000 });
    if (capture) await capture();
    if (how === 'none') return;
    await sleep(4300 + Math.random() * 1200);
    await pg.click('.g-stop');
  } else if (game === 'REACTION') {
    await pg.waitForSelector('.g-pad', { timeout: 20000 });
    if (capture) await capture('wait');
    if (how === 'none') return;
    if (how === 'early') { await sleep(800); await pg.click('.g-pad'); return; }
    await pg.waitForSelector('.g-pad.go', { timeout: 10000 });
    if (capture) await capture('go');
    await sleep(150 + Math.random() * 200);
    await pg.click('.g-pad');
  } else if (game === 'TIMING') {
    await pg.waitForSelector('.g-track', { timeout: 20000 });
    await sleep(1200 + Math.random() * 1000);
    if (capture) await capture();
    if (how === 'none') return;
    await pg.click('.g-stop');
  } else if (game === 'NUMBERS') {
    await pg.waitForSelector('.g-grid button', { timeout: 20000 });
    if (capture) await capture();
    if (how === 'none') return;
    if (how === 'miss') { await pg.locator('.g-grid button', { hasText: /^5$/ }).click(); }
    for (let n = 1; n <= 9; n++) {
      await pg.locator('.g-grid button', { hasText: new RegExp('^' + n + '$') }).click();
      await sleep(60);
      if (capture && n === 4) await capture('mid');
    }
  }
}

// 동점 만들기용: 화면이 시작(begin)한 뒤 같은 입력 기록을 먼저 제출한다. 반응속도는 신호 시각을 몰라 쓰지 않는다.
const FIXED = {
  FIVE_SECONDS: { wait: 5200, taps: [{ t: 5000, n: 0 }] },
  TIMING: { wait: 700, taps: [{ t: 500, n: 0 }] },
  NUMBERS: { wait: 3200, taps: [1, 2, 3, 4, 5, 6, 7, 8, 9].map((n, i) => ({ t: 1000 + i * 250, n })) },
};
async function playFixed(p, code, game) {
  const f = FIXED[game];
  await p.page.waitForSelector('.g-stop, .g-grid button', { timeout: 20000 });
  await sleep(f.wait);
  return api(p, 'post', '/api/duels/' + code + '/submit', { taps: f.taps });
}

async function readyAll(players) {
  for (const p of players) {
    await p.page.waitForSelector('#stage-btn:not([hidden]):not([disabled])', { timeout: 20000 });
    await p.page.click('#stage-btn');
  }
}

module.exports = { BASE, OUT, sleep, log, errors, launch, player, shot, state, api, createRoom, join, pickQuick, pickDirect, phase, waitPhase, play, playFixed, readyAll, FIXED };
