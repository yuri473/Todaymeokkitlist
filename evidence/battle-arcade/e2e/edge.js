// 예외·경계 상황: 동점→재대결, 모두 무기록→다시 한 번→무승부, 모두 같은 메뉴, 12명·많은 후보, 인원 초과,
// 이미 시작한 방, 없는 방, 상점 상태(검색 없음·사진 로딩·제한·오류), 연결 끊김, 불러오는 중, 나가기 확인.
const L = require('./lib');
const W = +(process.env.WIDTH || 390);
const LANG = process.env.LANG_UI || 'ko';
const P = process.env.PREFIX || ('e' + W + (LANG === 'en' ? 'en' : '') + '-');
const ONLY = (process.env.ONLY || 'tie,none,same,full,gone,shop,net').split(',');
const opt = { width: W, height: W >= 1000 ? 900 : 844, lang: LANG };

async function room(b, names) {
  const ps = [];
  for (let i = 0; i < names.length; i++) ps.push(await L.player(b, names[i], opt));
  const code = await L.createRoom(ps[0], names[0]);
  for (let i = 1; i < ps.length; i++) await L.join(ps[i], code, names[i]);
  return { ps, code };
}
async function startToReveal(host, code) {
  await host.page.click('#start-btn');
  if (await host.page.waitForSelector('#early-dialog[open]', { timeout: 1500 }).catch(() => null)) await host.page.click('#early-go');
  return L.waitPhase(host, code, ['REVEAL', 'RESULT']);
}

const scenarios = {
  // 동점: 반응속도가 아닌 종목이 나올 때까지 같은 입력 기록을 제출해 공동 1등을 만든다
  async tie(b) {
    const { ps: [h, g], code } = await room(b, ['방장', '유리']);
    for (let tries = 0; tries < 6; tries++) {
      await L.pickQuick(h, '치킨'); await L.pickQuick(g, '피자');
      await L.sleep(800);
      const s = await startToReveal(h, code);
      const game = s.round.game;
      await L.readyAll([h, g]);
      if (game === 'REACTION') {
        await Promise.all([L.play(h, game), L.play(g, game)]);
        await L.waitPhase(h, code, ['RESULT']);
        await h.page.waitForSelector('#again-btn'); await L.sleep(600); await h.page.click('#again-btn');
        await L.waitPhase(h, code, ['LOBBY']); await h.page.waitForSelector('#lobby-view:not([hidden])');
        continue;
      }
      const r = await Promise.all([L.playFixed(h, code, game), L.playFixed(g, code, game)]);
      L.log('fixed submit', game, JSON.stringify(r.map((x) => x.ok)));
      await L.waitPhase(h, code, ['TIE'], 30000);
      await h.page.waitForSelector('#stage-btn:not([hidden])');
      await L.sleep(500);
      await L.shot(h, P + 'tie-host'); await L.shot(g, P + 'tie-player');
      await g.page.click('#stage-btn'); // 동점자가 재대결 시작
      const s2 = await L.waitPhase(h, code, ['REVEAL']);
      L.log('rematch game', s2.round.game, s2.round.kind);
      await L.sleep(400); await L.shot(h, P + 'rematch-spin');
      await h.page.waitForSelector('#stage-btn:not([hidden])', { timeout: 10000 });
      await L.shot(h, P + 'rematch-reveal');
      await L.readyAll([h, g]);
      await Promise.all([L.play(h, s2.round.game), L.play(g, s2.round.game)]);
      const end = await L.waitPhase(h, code, ['RESULT', 'TIE'], 40000);
      L.log('after rematch', end.phase, end.result && end.result.type);
      await h.page.waitForSelector('#result-view:not([hidden]), #stage-view:not([hidden])'); await L.sleep(1200);
      await L.shot(h, P + 'rematch-result');
      return;
    }
    throw new Error('no tie produced');
  },
  // 모두 기록 없음 → 같은 종목 다시 한 번 → 또 없음 → 무승부(UNDECIDED)
  async none(b) {
    const { ps: [h, g], code } = await room(b, ['방장', '유리']);
    await L.pickQuick(h, '초밥'); await L.pickQuick(g, '라멘'); await L.sleep(800);
    const s = await startToReveal(h, code);
    await L.readyAll([h, g]);
    await Promise.all([L.play(h, s.round.game, 'none'), L.play(g, s.round.game, 'none')]);
    await h.page.waitForSelector('.my-record, #stage-btn:not([hidden])', { timeout: 30000 });
    if (await h.page.isVisible('.my-record')) await L.shot(h, P + 'none-submitted');
    const r = await L.waitPhase(h, code, ['REVEAL'], 40000);
    L.log('retry', r.round.kind, r.round.game);
    await h.page.waitForSelector('#stage-btn:not([hidden])'); await L.sleep(400);
    await L.shot(h, P + 'none-retry');
    await L.readyAll([h, g]);
    await Promise.all([L.play(h, s.round.game, 'none'), L.play(g, s.round.game, 'none')]);
    const end = await L.waitPhase(h, code, ['RESULT'], 40000);
    L.log('end', end.result.type);
    await h.page.waitForSelector('#result-view:not([hidden])'); await L.sleep(900);
    await L.shot(h, P + 'none-undecided');
    await L.shot(h, P + 'none-undecided-full', { full: true });
  },
  // 모두 같은 메뉴 → 게임 없이 결정
  async same(b) {
    const { ps: [h, g, g2], code } = await room(b, ['방장', '유리', '민수']);
    await L.pickQuick(h, '김치찌개'); await L.pickQuick(g, '김치찌개'); await L.pickQuick(g2, '김치찌개'); await L.sleep(900);
    await L.shot(h, P + 'same-lobby');
    await h.page.click('#start-btn');
    const end = await L.waitPhase(h, code, ['RESULT']);
    L.log('same', end.result.type);
    await h.page.waitForSelector('#result-view:not([hidden])'); await L.sleep(1200);
    await L.shot(h, P + 'same-result');
  },
  // 12명이 서로 다른 메뉴 → 많은 후보, 13번째는 인원 초과
  async full(b) {
    const names = ['방장', '유리', '민수', '소라', '지훈', '하나', '은지', '태현', '서연', '도윤', '예린', '준호'];
    const menus = ['치킨', '피자', '햄버거', '삼겹살', '초밥', '떡볶이', '짜장면', '김치찌개', '마라탕', '돈가스', '파스타', '라멘'];
    const { ps, code } = await room(b, names);
    for (let i = 0; i < ps.length; i++) await L.pickQuick(ps[i], menus[i]);
    await L.sleep(1200);
    await L.shot(ps[0], P + 'full-lobby');
    await L.shot(ps[0], P + 'full-lobby-all', { full: true });
    await L.shot(ps[5], P + 'full-lobby-guest');
    const x = await L.player(b, 'extra', opt);
    await L.join(x, code, '열셋');
    await x.page.waitForSelector('#gone-view:not([hidden])', { timeout: 10000 });
    await L.shot(x, P + 'gone-full');
    // 12명 게임 하나 끝까지
    const s = await startToReveal(ps[0], code);
    await L.readyAll(ps);
    await L.sleep(500);
    await Promise.all(ps.map((p, i) => L.play(p, s.round.game, i === 11 ? 'none' : 'good', i === 0 ? async (tag) => L.shot(ps[0], P + 'full-play' + (tag ? '-' + tag : '')) : null)));
    await ps[0].page.waitForSelector('.my-record, #result-view:not([hidden])', { timeout: 30000 });
    if (await ps[0].page.isVisible('.my-record')) await L.shot(ps[0], P + 'full-submitted', { full: true });
    await L.waitPhase(ps[0], code, ['RESULT', 'TIE'], 40000);
    await ps[0].page.waitForSelector('#result-view:not([hidden]), #stage-view:not([hidden])'); await L.sleep(1200);
    await L.shot(ps[0], P + 'full-result');
    await L.shot(ps[0], P + 'full-result-all', { full: true });
  },
  // 시간 초과: 한 명은 아무것도 안 하고, 한 명은 시작 후 창을 닫아 서버 마감까지 결과가 기다린다
  async timeout(b) {
    const { ps: [h, g, c], code } = await room(b, ['방장', '유리', '민수']);
    await L.pickQuick(h, '치킨'); await L.pickQuick(g, '피자'); await L.pickQuick(c, '초밥'); await L.sleep(800);
    const s = await startToReveal(h, code);
    await L.readyAll([h, g, c]);
    await c.page.waitForSelector('#play-area .g-stop, #play-area .g-pad, #play-area .g-grid', { timeout: 20000 });
    await c.ctx.close(); // 연결 끊김: 제출하지 않음
    await Promise.all([L.play(h, s.round.game, 'none'), L.play(g, s.round.game, 'good')]);
    await h.page.waitForSelector('.my-record', { timeout: 30000 }); await L.sleep(1500);
    await L.shot(h, P + 'timeout-norecord');
    await L.shot(g, P + 'timeout-other');
    const end = await L.waitPhase(h, code, ['RESULT', 'REVEAL'], 60000);
    L.log('timeout end', end.phase, end.result && end.result.type);
    await h.page.waitForSelector('#result-view:not([hidden]), #stage-view:not([hidden])'); await L.sleep(1200);
    await L.shot(h, P + 'timeout-result');
  },
  async gone(b) {
    const x = await L.player(b, 'x', opt);
    await x.page.goto(L.BASE + '/duels/AAAABBBBCCCCDDDD');
    await x.page.waitForSelector('#gone-view:not([hidden])'); await L.shot(x, P + 'gone-notfound');
    const { ps: [h, g], code } = await room(b, ['방장', '유리']);
    await L.pickQuick(h, '치킨'); await L.pickQuick(g, '피자'); await L.sleep(800);
    await startToReveal(h, code);
    const late = await L.player(b, 'late', opt);
    await late.page.goto(L.BASE + '/duels/' + code);
    await late.page.waitForSelector('#gone-view:not([hidden])'); await L.shot(late, P + 'gone-started');
    await x.page.goto(L.BASE + '/duels/join?code=zz');
    await x.page.waitForSelector('#step-mode:not([hidden])'); await L.shot(x, P + 'join-error');
  },
  async shop(b) {
    const { ps: [h, g], code } = await room(b, ['방장', '유리']);
    await L.pickQuick(g, '피자');
    await h.page.click('#add-open'); await h.page.waitForSelector('#shop-view:not([hidden])');
    // 사진 검색을 늦게 돌려 로딩 상태를 본다
    await h.page.route('**/photos?q=*', async (r) => { await L.sleep(2500); await r.continue(); });
    await h.page.fill('#add-name', '훠궈');
    await L.sleep(900); await L.shot(h, P + 'shop-search-loading');
    await L.sleep(2600); await L.shot(h, P + 'shop-search-done');
    await h.page.unroute('**/photos?q=*');
    await h.page.route('**/photos?q=*', (r) => r.fulfill({ status: 429, contentType: 'application/json', body: JSON.stringify({ error: { code: 'RATE_LIMITED', message: 'x' } }) }));
    await h.page.fill('#add-name', '훠궈탕'); await L.sleep(1200); await L.shot(h, P + 'shop-limit');
    await h.page.unroute('**/photos?q=*');
    await h.page.route('**/photos?q=*', (r) => r.fulfill({ status: 500, contentType: 'application/json', body: '{}' }));
    await h.page.fill('#add-name', '훠궈면'); await L.sleep(1200); await L.shot(h, P + 'shop-error');
    await h.page.unroute('**/photos?q=*');
    await h.page.fill('#add-name', '피'); await L.sleep(1200); await L.shot(h, P + 'shop-filter');
    await h.page.fill('#add-name', ''); await L.sleep(300);
    await h.page.fill('#add-name', '   '); await h.page.evaluate(() => document.getElementById('direct-box').hidden = false); await h.page.click('#add-submit'); await L.sleep(500);
    await L.shot(h, P + 'shop-name-error');
    await h.page.click('#add-cancel'); await h.page.waitForSelector('#lobby-view:not([hidden])');
    await h.page.click('#hud-back'); await h.page.waitForSelector('#leave-dialog[open]'); await L.shot(h, P + 'leave-confirm');
    await h.page.click('#leave-stay');
    // 참가자 화면: 메뉴를 아직 안 고른 참가자 3번째
    const g2 = await L.player(b, 'g2', opt); await L.join(g2, code, '민수'); await L.sleep(900);
    await L.shot(g2, P + 'guest-nopick');
    // 같은 닉네임으로 참가 → 오류
    const g3 = await L.player(b, 'g3', opt);
    await g3.page.goto(L.BASE + '/duels/' + code); await g3.page.waitForSelector('#join-view:not([hidden])');
    await g3.page.fill('#join-nickname', '유리'); await g3.page.click('#join-form button[type=submit]');
    await g3.page.waitForSelector('#join-error:not([hidden])'); await L.shot(g3, P + 'join-dup');
  },
  async net(b) {
    const { ps: [h], code } = await room(b, ['방장']);
    await h.ctx.setOffline(true); await L.sleep(2500); await L.shot(h, P + 'offline');
    await h.ctx.setOffline(false); await L.sleep(1500); await L.shot(h, P + 'reconnected');
    const y = await L.player(b, 'y', opt);
    await y.page.route('**/api/duels/' + code, async (r) => { await L.sleep(4000); await r.continue(); });
    y.page.goto(L.BASE + '/duels/' + code).catch(() => {});
    await L.sleep(1500); await L.shot(y, P + 'loading');
  },
};

(async () => {
  const b = await L.launch();
  for (const name of ONLY) {
    L.log('== scenario', name);
    try { await scenarios[name](b); } catch (e) { L.log('FAILED', name, e.message); L.errors.push(name + ': ' + e.message); }
  }
  console.log('errors', L.errors);
  await b.close();
  if (L.errors.length) process.exit(2);
})();
