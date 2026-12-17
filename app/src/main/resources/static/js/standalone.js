/*
 * 독립 미니게임 (명세 §6, FR-07). 서버·DB·로그인 없음, 같은 GameCore 사용.
 * 룰렛·핀볼·사다리: 메뉴 2–36개 균등 추첨. 5초: 한 기기에서 메뉴별로 번갈아 측정, 최소 오차 승리.
 */
(function () {
  'use strict';
  const Core = window.GameCore;
  const $ = (id) => document.getElementById(id);

  const DICT = {
    ko: {
      brand: '오늘 뭐 빼? · 미니게임', description: '메뉴를 직접 입력하고 네 가지 게임으로 골라요. 서버 없이도 실행됩니다.', resultTitle: '결정된 메뉴', toggle: 'English',
      ROULETTE: '룰렛', PINBALL: '자동 핀볼', LADDER: '사다리타기', FIVE_SECONDS: '5초 맞추기',
      menusLabel: '메뉴 (한 줄에 하나, 2–36개)', menusHint: '입력한 메뉴 이름은 그대로 표시돼요.',
      sample: '샘플 메뉴 넣기', count: '{n}개', tooFew: '메뉴를 2개 이상 입력해 주세요.', tooMany: '메뉴는 최대 36개까지예요.',
      spin: '돌리기', drop: '공 떨어뜨리기', again: '다시 하기', winner: '{name}!',
      ladderLead: '출발 번호를 눌러 주세요.', ladderStart: '사다리 만들기',
      fiveLead: '메뉴마다 차례로 감으로 5초를 세고 멈춰요. 오차가 가장 작은 메뉴가 이겨요. 10초가 넘으면 기록 없음.',
      fiveStart: '시작', turn: '{name} 차례', ready: '준비되면 시작을 누르세요.', go: '5초라고 생각될 때 STOP!',
      stop: 'STOP', next: '다음 차례', record: '{name}: {sec}초 · 오차 {err}ms', none: '{name}: 기록 없음',
      fiveTie: '동점이라 공동 1위 중에서 추첨했어요.', fiveRetry: '모두 기록이 없어요. 다시 시작해 주세요.',
      samples: ['떡볶이', '김밥', '짜장면', '초밥', '피자', '치킨', '쌀국수', '샐러드'],
    },
    en: {
      brand: 'What Should We Skip? · Mini games', description: 'Enter your menus and choose with four games, even offline.', resultTitle: 'Selected menu', toggle: '한국어',
      ROULETTE: 'Roulette', PINBALL: 'Auto pinball', LADDER: 'Ladder', FIVE_SECONDS: '5-second challenge',
      menusLabel: 'Menus (one per line, 2–36)', menusHint: 'Names are shown exactly as you type them.',
      sample: 'Use sample menus', count: '{n}', tooFew: 'Enter at least 2 menus.', tooMany: 'Up to 36 menus.',
      spin: 'Spin', drop: 'Drop the ball', again: 'Play again', winner: '{name}!',
      ladderLead: 'Tap a starting number.', ladderStart: 'Build ladder',
      fiveLead: 'Take turns per menu: count 5 seconds in your head and stop. Smallest error wins. Over 10s = no record.',
      fiveStart: 'Start', turn: "{name}'s turn", ready: 'Press Start when ready.', go: 'STOP when you think it is 5 seconds!',
      stop: 'STOP', next: 'Next turn', record: '{name}: {sec}s · error {err}ms', none: '{name}: no record',
      fiveTie: 'Tie, so one of the tied menus was drawn.', fiveRetry: 'No records. Please start again.',
      samples: ['Tteokbokki', 'Gimbap', 'Jajangmyeon', 'Sushi', 'Pizza', 'Fried Chicken', 'Pho', 'Salad'],
    },
  };
  const TYPES = ['ROULETTE', 'PINBALL', 'LADDER', 'FIVE_SECONDS'];
  // 저장된 언어(앱에서 고른 값 포함) → 앱의 lang 쿠키 → 기본 한국어
  let lang = (function () {
    try { const v = localStorage.getItem('tmk-lang'); if (v === 'en' || v === 'ko') return v; } catch (e) { /* file:// 등 */ }
    return /(?:^|; )lang=en/.test(document.cookie) ? 'en' : 'ko';
  })();
  let type = 'ROULETTE';
  let busy = false;
  let fiveRun = null;

  const t = (k, vars) => {
    let s = DICT[lang][k] || k;
    if (vars) for (const [a, b] of Object.entries(vars)) s = s.split('{' + a + '}').join(String(b));
    return s;
  };
  function el(tag, attrs, ...kids) {
    const e = document.createElement(tag);
    if (attrs) for (const [k, v] of Object.entries(attrs)) {
      if (v == null || v === false) continue;
      if (k === 'class') e.className = v; else if (k === 'text') e.textContent = v;
      else if (k.startsWith('on')) e.addEventListener(k.slice(2), v); else e.setAttribute(k, v === true ? '' : v);
    }
    kids.forEach((c) => c && e.append(c));
    return e;
  }
  const btn = (text, onclick, cls) => el('button', { type: 'button', class: 'btn ' + (cls || ''), text, onclick });
  const status = (m) => { $('status').textContent = m || ''; };

  function menus() {
    return $('menus').value.split('\n').map((x) => x.trim()).filter(Boolean)
      .filter((x, i, a) => a.indexOf(x) === i).slice(0, 37);
  }
  function validMenus() {
    const m = menus();
    if (m.length < 2) { status(t('tooFew')); return null; }
    if (m.length > 36) { status(t('tooMany')); return null; }
    status('');
    return m;
  }

  // ------------------------------------------------------------ 화면

  function renderChrome() {
    document.documentElement.lang = lang;
    $('brand').textContent = t('brand');
    document.title = t('brand'); // 탭 제목도 언어를 따른다 (B3 영어 모드 QA)
    $('game-heading').textContent = t(type);
    $('game-description').textContent = t('description');
    $('lang-toggle').textContent = t('toggle');
    $('menus-label').textContent = t('menusLabel');
    $('menus-hint').textContent = t('menusHint');
    $('sample').textContent = t('sample');
    $('count').textContent = t('count', { n: menus().length });
    const tabs = $('tabs');
    tabs.replaceChildren(...TYPES.map((k) => el('button', {
      type: 'button', class: 'chip', role: 'tab', 'aria-selected': String(k === type), 'aria-pressed': String(k === type),
      text: t(k), onclick: () => { if (busy) return; type = k; fiveRun = null; renderChrome(); renderStage(); },
    })));
  }

  function renderStage() {
    const stage = $('stage');
    stage.replaceChildren();
    $('actions').replaceChildren();
    ({ ROULETTE: stageWheel, PINBALL: stageWheel, LADDER: stageLadder, FIVE_SECONDS: stageFive })[type](stage);
  }

  function finish(stage, name) {
    stage.append(el('div', { class: 'game-result' }, el('p', { class: 'muted', text: t('resultTitle') }),
      el('p', { class: 'final-menu', text: t('winner', { name }) })));
    busy = false;
    $('actions').replaceChildren(btn(t('again'), () => renderStage(), 'primary block'));
  }

  // 룰렛·핀볼: 균등 추첨 → 같은 코어로 재생
  function stageWheel(stage) {
    const canvas = el('canvas', { class: 'game-canvas' });
    stage.append(canvas);
    const preview = menus().length >= 2 ? menus().slice(0, 36) : DICT[lang].samples;
    const slices = preview.map((label) => ({ label, weight: 1 }));
    if (type === 'ROULETTE') Core.roulette(canvas, slices, 0, { durationMs: 0, seed: 'preview' });
    else Core.pinball(canvas, slices, 0, { durationMs: 0, seed: 'preview' });
    $('actions').replaceChildren(btn(type === 'ROULETTE' ? t('spin') : t('drop'), () => {
      const m = validMenus();
      if (!m || busy) return;
      busy = true;
      const sl = m.map((label) => ({ label, weight: 1 }));
      const winner = Core.randInt(sl.length);
      $('actions').replaceChildren();
      const run = type === 'ROULETTE' ? Core.roulette : Core.pinball;
      run(canvas, sl, winner, { durationMs: 4000, seed: String(Math.random()) }).then(() => finish(stage, m[winner]));
    }, 'primary block'));
  }

  // 사다리: 도착 메뉴를 셔플하고 가로선 생성, 사용자가 출발 번호 선택
  function stageLadder(stage) {
    $('actions').replaceChildren(btn(t('ladderStart'), () => {
      const m = validMenus();
      if (!m) return;
      const bottoms = Core.shuffle(m);
      const lad = Core.buildLadder(m.length);
      const box = el('div', { class: 'ladder-box' });
      stage.replaceChildren(el('p', { text: t('ladderLead') }), box);
      $('actions').replaceChildren();
      Core.ladder(box, { slots: m.length, onPick: (n) => {
        if (busy) return;
        busy = true;
        const steps = Core.ladderPath(lad, n - 1);
        const end = steps[steps.length - 1].col;
        Core.ladder(box, { slots: m.length, levels: lad.levels, rungs: lad.rungs, bottoms, start: n - 1 })
          .then(() => finish(stage, bottoms[end]));
      } });
    }, 'primary block'));
  }

  // 5초: 메뉴별로 번갈아 카운트다운 → 측정
  function stageFive(stage) {
    stage.append(el('p', { text: t('fiveLead') }));
    $('actions').replaceChildren(btn(t('fiveStart'), () => {
      const m = validMenus();
      if (!m) return;
      busy = true;
      fiveRun = { menus: m, i: 0, records: [] };
      fiveTurn(stage);
    }, 'primary block'));
  }

  function fiveTurn(stage) {
    const run = fiveRun;
    const name = run.menus[run.i];
    const big = el('p', { class: 'five-display', 'aria-live': 'assertive' });
    const note = el('p', { class: 'muted', text: t('ready') });
    stage.replaceChildren(el('p', { class: 'big', text: t('turn', { name }) }), big, note, recordsList(run));
    const stop = btn(t('stop'), null, 'primary block stop');
    stop.disabled = true;
    $('actions').replaceChildren(btn(t('fiveStart'), () => {
      $('actions').replaceChildren(stop);
      const startAt = performance.now() + 3000;
      let raf;
      let done = false;
      const end = (elapsed) => {
        if (done) return;
        done = true;
        cancelAnimationFrame(raf);
        run.records.push({ name, elapsed });
        run.i++;
        if (run.i < run.menus.length) {
          $('actions').replaceChildren(btn(t('next'), () => fiveTurn(stage), 'primary block'));
          stage.replaceChildren(el('p', { class: 'big', text: elapsed == null ? t('none', { name }) : t('record', { name, sec: (elapsed / 1000).toFixed(2), err: Core.errorMs(elapsed) }) }), recordsList(run));
        } else fiveFinish(stage);
      };
      stop.addEventListener('click', () => {
        const e = Math.round(performance.now() - startAt);
        if (e >= 0) end(e);
      });
      const loop = () => {
        const rem = startAt - performance.now();
        if (rem > 0) { big.textContent = String(Math.ceil(rem / 1000)); }
        else if (-rem <= 10000) { big.textContent = '?'; note.textContent = t('go'); stop.disabled = false; }
        else { end(null); return; } // 10초 초과 = 기록 없음
        raf = requestAnimationFrame(loop);
      };
      loop();
    }, 'primary block'));
  }

  function recordsList(run) {
    return el('ul', { class: 'list' }, ...run.records.map((r) => el('li', {
      text: r.elapsed == null ? t('none', { name: r.name }) : t('record', { name: r.name, sec: (r.elapsed / 1000).toFixed(2), err: Core.errorMs(r.elapsed) }),
    })));
  }

  function fiveFinish(stage) {
    const valid = fiveRun.records.filter((r) => r.elapsed != null);
    stage.replaceChildren(recordsList(fiveRun));
    if (!valid.length) {
      stage.append(el('p', { text: t('fiveRetry') }));
      busy = false;
      $('actions').replaceChildren(btn(t('again'), () => renderStage(), 'primary block'));
      return;
    }
    const best = Math.min(...valid.map((r) => Core.errorMs(r.elapsed)));
    const tied = valid.filter((r) => Core.errorMs(r.elapsed) === best);
    if (tied.length > 1) stage.append(el('p', { class: 'muted', text: t('fiveTie') }));
    finish(stage, tied[Core.randInt(tied.length)].name);
  }

  // ------------------------------------------------------------ 시작

  $('lang-toggle').addEventListener('click', () => {
    lang = lang === 'ko' ? 'en' : 'ko';
    try { localStorage.setItem('tmk-lang', lang); } catch (e) { /* file:// 등에서 저장 불가 */ }
    if (!busy) { renderChrome(); renderStage(); } else renderChrome();
  });
  $('sample').addEventListener('click', () => { $('menus').value = DICT[lang].samples.join('\n'); renderChrome(); if (!busy) renderStage(); });
  $('menus').addEventListener('input', () => { $('count').textContent = t('count', { n: menus().length }); });
  renderChrome();
  renderStage();
})();
