const L = require('./lib');
(async () => {
  const b = await L.launch();
  const login = async (p, u) => { await p.page.goto(L.BASE + '/login'); await p.page.fill('#username', u); await p.page.fill('#password', 'demo-pass-2026'); await p.page.click('form button[type=submit]'); await p.page.waitForLoadState('networkidle'); };
  const h = await L.player(b, 'demo1'); await login(h, 'demo1');
  await h.page.goto(L.BASE + '/duels#ready'); await h.page.waitForSelector('#step-ready:not([hidden])');
  const fixed = await h.page.isVisible('#name-show'), name = await h.page.textContent('#name-show'), inputVisible = await h.page.isVisible('#nickname');
  await L.shot(h, 'login-ready');
  await h.page.click('#create-form button[type=submit]'); await h.page.waitForURL(/\/duels\/[A-Z0-9]+/);
  const code = h.page.url().split('/duels/')[1];
  const g = await L.player(b, 'demo2'); await login(g, 'demo2');
  await g.page.goto(L.BASE + '/duels/' + code); await g.page.waitForSelector('#join-view:not([hidden])');
  await L.shot(g, 'login-join');
  const gname = await g.page.textContent('#join-show');
  await g.page.click('#join-form button[type=submit]'); await g.page.waitForSelector('#lobby-view:not([hidden])');
  const st = await L.state(h, code);
  // 접근성 감소 설정: 슬롯이 돌지 않고 바로 종목이 보인다
  const r = await L.player(b, 'rm', { reduced: true }); await L.join(r, code, '모션끔');
  await L.pickQuick(h, '치킨'); await L.pickQuick(g, '피자'); await L.pickQuick(r, '피자'); await L.sleep(800);
  await h.page.click('#start-btn'); await L.waitPhase(h, code, ['REVEAL']);
  await L.sleep(300); const slotHidden = await r.page.isHidden('#slot'); const btn = await r.page.isVisible('#stage-btn');
  await L.shot(r, 'reduced-reveal');
  console.log(JSON.stringify({ fixed, name, inputVisible, gname, players: st.players.map((p) => p.nickname), reducedSlotHidden: slotHidden, reducedReadyBtn: btn }), L.errors);
  await b.close();
})().catch((e) => { console.error(e); process.exit(1); });
