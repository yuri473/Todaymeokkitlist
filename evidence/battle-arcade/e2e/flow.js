// 본 흐름: 방장+참가자 3명, 메뉴 3개, 조기 시작(1명 구경), 4종 게임을 실제로 모두 플레이할 때까지 반복.
// WIDTH, LANG, PREFIX, ROUNDS 환경 변수로 폭·언어·파일 이름 앞부분·최대 판 수를 바꾼다.
const L = require('./lib');
const W = +(process.env.WIDTH || 390);
const LANG = process.env.LANG_UI || 'ko';
const P = process.env.PREFIX || ('f' + W + (LANG === 'en' ? 'en' : '') + '-');
const MAX_ROUNDS = +(process.env.ROUNDS || 8);
const ALL = process.env.ALL !== '0';

(async () => {
  const b = await L.launch();
  const opt = { width: W, height: W >= 1000 ? 900 : 844, lang: LANG };
  const h = await L.player(b, 'host', opt), g1 = await L.player(b, 'g1', opt), g2 = await L.player(b, 'g2', opt), g3 = await L.player(b, 'g3', opt);
  const N = LANG === 'en' ? ['Jeong', 'Yuri', 'Minsu', 'Sora'] : ['정경', '유리', '민수', '소라'];
  const code = await L.createRoom(h, N[0], { shots: P + '0-' });
  await L.shot(h, P + '1-lobby-empty');
  await L.join(g1, code, N[1], { shots: P + '1-join' });
  await L.join(g2, code, N[2]);
  await L.join(g3, code, N[3]);
  const seen = new Set();
  let round = 0;
  const games = () => [...seen].filter((x) => !x.startsWith('_')).length;
  while (round < MAX_ROUNDS && (games() < 4 || round < 2)) {
    round++;
    const R = P + 'r' + round + '-';
    await L.pickQuick(h, '치킨');
    await L.pickQuick(g1, '피자');
    if (round === 1) await L.shot(h, R + 'lobby-duo');
    await L.pickQuick(g2, '떡볶이');
    if (round === 1) { await L.sleep(900); await L.shot(h, R + 'lobby-host'); await L.shot(g1, R + 'lobby-guest'); }
    // 1판: 소라는 고르지 않고 방장이 먼저 시작(조기 시작 확인) → 소라는 구경
    const early = round === 1;
    if (!early) await L.pickQuick(g3, '치킨');
    await L.sleep(900);
    await h.page.click('#start-btn');
    if (early) {
      await h.page.waitForSelector('#early-dialog[open]');
      await L.shot(h, R + 'early-confirm');
      await h.page.click('#early-go');
    }
    const s = await L.waitPhase(h, code, ['REVEAL', 'RESULT']);
    if (s.phase === 'RESULT') { L.log('result without game', s.result.type); break; }
    const game = s.round.game;
    seen.add(game);
    L.log('round', round, 'game', game);
    await L.sleep(350);
    if (!seen.has('_spin')) { await L.shot(h, R + 'reveal-spin'); seen.add('_spin'); }
    await h.page.waitForSelector('#stage-btn:not([hidden])', { timeout: 10000 });
    await L.shot(h, R + 'reveal');
    if (early) { await g3.page.waitForSelector('#stage-view:not([hidden])'); await L.sleep(500); await L.shot(g3, R + 'spectate'); }
    const inPlay = early ? [h, g1, g2] : [h, g1, g2, g3];
    // 게임 중 나가기 제한 안내
    if (round === 1) {
      await g1.page.click('#hud-back');
      await g1.page.waitForSelector('#lock-dialog[open]');
      await L.shot(g1, R + 'leave-locked');
      await g1.page.click('#lock-stay');
    }
    await h.page.click('#stage-btn');
    await L.sleep(500);
    await L.shot(h, R + 'reveal-ready1');
    await L.readyAll(inPlay.slice(1));
    await h.page.waitForSelector('.countdown', { timeout: 15000 });
    await L.sleep(300);
    await L.shot(h, R + 'countdown');
    // 실제 플레이: 방장은 잘, 2판째 민수는 아무것도 안 해서 시간 초과, 반응속도에서는 유리가 너무 일찍 누름
    const howOf = (p) => (p === g2 && round === 2) ? 'none' : (p === g1 && game === 'REACTION' && !seen.has('_early')) ? 'early' : (p === g1 && game === 'NUMBERS') ? 'miss' : 'good';
    const hows = new Map(inPlay.map((p) => [p, howOf(p)]));
    if (game === 'REACTION' && hows.get(g1) === 'early') seen.add('_early');
    let shotPlay = 0;
    await Promise.all(inPlay.map((p) => L.play(p, game, hows.get(p), p === h ? async (tag) => { await L.shot(h, R + 'play-' + game + (tag ? '-' + tag : '')); shotPlay++; } : null)));
    // 모두 빨리 끝내면 바로 결과가 나와 대기 화면이 지나갈 수 있다
    await h.page.waitForSelector('.my-record, #result-view:not([hidden])', { timeout: 30000 });
    if (await h.page.isVisible('.my-record')) await L.shot(h, R + 'submitted');
    if (round === 2) { await g2.page.waitForSelector('.my-record, #result-view:not([hidden])', { timeout: 30000 }).catch(() => {}); if (await g2.page.isVisible('.my-record')) await L.shot(g2, R + 'submitted-timeout'); }
    if (game === 'REACTION' && seen.has('_early')) { await g1.page.waitForSelector('.my-record, #result-view:not([hidden])', { timeout: 15000 }).catch(() => {}); if (await g1.page.isVisible('.my-record')) await L.shot(g1, R + 'submitted-early'); }
    const end = await L.waitPhase(h, code, ['RESULT', 'TIE', 'REVEAL'], 40000);
    L.log('end', end.phase, end.result && end.result.type, end.result && end.result.menu);
    if (end.phase !== 'RESULT') { L.log('not result, stop'); break; }
    await h.page.waitForSelector('#result-view:not([hidden])');
    await L.sleep(1200);
    await L.shot(h, R + 'result');
    await L.shot(h, R + 'result-full', { full: true });
    if (round === 1) await L.shot(g3, R + 'result-spectator');
    await h.page.click('#again-btn');
    await L.waitPhase(h, code, ['LOBBY']);
    await h.page.waitForSelector('#lobby-view:not([hidden])');
    if (!ALL && round >= 1) break;
  }
  console.log('code', code, 'games', [...seen].filter((x) => !x.startsWith('_')), 'errors', L.errors);
  await b.close();
  if (L.errors.length) process.exit(2);
})().catch((e) => { console.error(e); process.exit(1); });
