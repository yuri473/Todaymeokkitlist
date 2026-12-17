// 메뉴 배틀 종목 (design/b-screens D1). 채점 규칙은 서버 DuelRules.java와 같고, 두 구현은
// test/resources/duel-cases.json을 함께 통과한다. 최종 판정은 서버가 다시 계산한 값이며 여기 값은 화면용이다.
// 측정: 내 기기에서 시작 순간부터 performance.now()로 잰 입력 시각(0.1ms 단위)만 서버로 보낸다.
(function (root) {
  'use strict';
  const R = {
    FIVE_TARGET_MS: 5000, REACTION_IGNORE_MS: 500, REACTION_WINDOW_MS: 2000,
    TIMING_ONE_WAY_MS: 1000, MISS_PENALTY_MS: 500, MAX_TAPS: 60,
    LIMIT: { FIVE_SECONDS: 10000, REACTION: 8000, TIMING: 10000, NUMBERS: 15000 },
    UNIT: { FIVE_SECONDS: 'MS', REACTION: 'MS', TIMING: 'BASIS_POINT', NUMBERS: 'MS' },
  };

  // Java Math.round와 같은 반올림(.5는 위로)
  const round = (x) => Math.floor(x + 0.5);

  function wellFormed(game, taps) {
    if (!Array.isArray(taps) || taps.length > R.MAX_TAPS) return false;
    let prev = 0;
    for (const tap of taps) {
      if (typeof tap.t !== 'number' || Number.isNaN(tap.t) || tap.t < prev || tap.t > R.LIMIT[game]) return false;
      const n = tap.n || 0;
      if (game === 'NUMBERS' ? (n < 1 || n > 9) : n !== 0) return false;
      prev = tap.t;
    }
    return true;
  }

  function timingX(t) { // 0(왼쪽)..1(오른쪽), 편도 1초 왕복
    const phase = t % (2 * R.TIMING_ONE_WAY_MS);
    return (phase <= R.TIMING_ONE_WAY_MS ? phase : 2 * R.TIMING_ONE_WAY_MS - phase) / R.TIMING_ONE_WAY_MS;
  }

  function timingError(t) {
    const phase = t % (2 * R.TIMING_ONE_WAY_MS);
    const x = phase <= R.TIMING_ONE_WAY_MS ? phase : 2 * R.TIMING_ONE_WAY_MS - phase;
    return round(Math.abs(x - R.TIMING_ONE_WAY_MS / 2) * 10000 / R.TIMING_ONE_WAY_MS);
  }

  /** 점수(작을수록 좋음). 무기록·실격이면 null. */
  function score(game, params, taps) {
    if (!wellFormed(game, taps)) return null;
    switch (game) {
      case 'FIVE_SECONDS': return taps.length ? Math.abs(round(taps[0].t) - R.FIVE_TARGET_MS) : null;
      case 'TIMING': return taps.length ? timingError(taps[0].t) : null;
      case 'REACTION':
        for (const tap of taps) {
          const t = round(tap.t);
          if (t < R.REACTION_IGNORE_MS) continue;
          if (t < params.signalMs || t > params.signalMs + R.REACTION_WINDOW_MS) return null;
          return t - params.signalMs;
        }
        return null;
      case 'NUMBERS': {
        let next = 1, misses = 0;
        for (const tap of taps) {
          if (tap.n === next) { if (++next === 10) return round(tap.t) + misses * R.MISS_PENALTY_MS; } else misses++;
        }
        return null;
      }
      default: return null;
    }
  }

  /** 화면 표시: ms는 0.001초, 타이밍은 0.01% 단위. 판정 단위와 같아서 같은 값으로 보이면 동점이다. */
  function format(unit, value, t) {
    if (value === null || value === undefined) return null;
    if (unit === 'BASIS_POINT') return t('duel.unit.percent', { v: (value / 100).toFixed(2) });
    return t('duel.unit.sec', { v: (value / 1000).toFixed(3) });
  }

  // ------------------------------------------------------------ 플레이 화면 (arcade.css의 g-* 모양. 꾸밈은 측정·입력에 관여하지 않는다)
  // play(area, params, t, done): area에 조작 화면을 그리고, 끝나면 done(taps)를 한 번 부른다.

  function el(tag, cls, text) {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined) e.textContent = text;
    return e;
  }

  function session(game, done) {
    const t0 = performance.now();
    const taps = [];
    let finished = false;
    const timers = [];
    const s = {
      now: () => Math.round((performance.now() - t0) * 10) / 10,
      tap(n) { if (!finished && taps.length < R.MAX_TAPS) taps.push({ t: s.now(), n: n || 0 }); },
      later(ms, fn) { timers.push(setTimeout(fn, ms)); },
      frame(fn) { const loop = () => { if (!finished) { fn(); requestAnimationFrame(loop); } }; requestAnimationFrame(loop); },
      end() {
        if (finished) return;
        finished = true;
        timers.forEach(clearTimeout);
        done(taps.slice());
      },
      get finished() { return finished; },
    };
    s.later(R.LIMIT[game] + 50, () => s.end()); // 제한 시간: 입력 없으면 무기록
    return s;
  }

  const games = {
    FIVE_SECONDS(area, params, t, done) {
      const s = session('FIVE_SECONDS', done);
      area.append(el('div', 'g-display', '?.??'));
      const stop = el('button', 'ac-btn g-stop', t('duel.stop'));
      stop.type = 'button';
      stop.addEventListener('click', () => { s.tap(0); s.end(); });
      area.append(stop);
      stop.focus();
    },
    REACTION(area, params, t, done) {
      const s = session('REACTION', done);
      const pad = el('button', 'g-pad', t('duel.reaction.wait'));
      pad.type = 'button';
      pad.addEventListener('pointerdown', (e) => {
        e.preventDefault();
        const now = s.now();
        if (now < R.REACTION_IGNORE_MS) return; // 시작 직후 0.5초는 무시
        s.tap(0);
        if (now < params.signalMs) { pad.classList.add('out'); pad.textContent = t('duel.reaction.out'); }
        s.end();
      });
      // 신호 시각은 시작 기준 고정값이라 그리기 지연과 상관없이 같은 기준으로 잰다
      s.frame(() => {
        if (s.now() >= params.signalMs && !pad.classList.contains('go')) { pad.classList.add('go'); pad.textContent = t('duel.reaction.go'); }
      });
      s.later(params.signalMs + R.REACTION_WINDOW_MS + 20, () => s.end());
      area.append(pad);
      pad.focus();
    },
    TIMING(area, params, t, done) {
      const s = session('TIMING', done);
      const track = el('div', 'g-track');
      track.setAttribute('aria-hidden', 'true');
      const bar = el('span', 'g-bar');
      track.append(bar);
      const left = el('p', 'g-hud');
      s.frame(() => {
        bar.style.setProperty('--x', (timingX(s.now()) * 100).toFixed(2) + '%'); // CSP: CSSOM으로만 바꾼다
        left.textContent = t('duel.timeLeft', { n: Math.max(0, Math.ceil((R.LIMIT.TIMING - s.now()) / 1000)) });
      });
      const stop = el('button', 'ac-btn g-stop', t('duel.stop'));
      stop.type = 'button';
      stop.addEventListener('click', () => { s.tap(0); s.end(); });
      area.append(track, left, stop);
      stop.focus();
    },
    NUMBERS(area, params, t, done) {
      const s = session('NUMBERS', done);
      const grid = el('div', 'g-grid');
      const info = el('p', 'g-hud');
      let next = 1, misses = 0;
      const show = () => {
        info.textContent = t('duel.numbers.next', { n: next, m: misses });
        if (misses) info.append(' ', el('span', 'penalty', t('duel.numbers.penalty', { s: (misses * R.MISS_PENALTY_MS / 1000).toFixed(1) })));
      };
      for (const n of params.layout) {
        const b = el('button', '', String(n));
        b.type = 'button';
        b.addEventListener('pointerdown', (e) => {
          e.preventDefault();
          if (s.finished || b.classList.contains('done')) return;
          s.tap(n);
          if (n === next) { b.classList.add('done'); next++; } else {
            misses++;
            b.classList.add('miss');
            setTimeout(() => b.classList.remove('miss'), 300);
          }
          show();
          if (next === 10) s.end();
        });
        grid.append(b);
      }
      const left = el('p', 'g-hud');
      s.frame(() => { left.textContent = t('duel.timeLeft', { n: Math.max(0, Math.ceil((R.LIMIT.NUMBERS - s.now()) / 1000)) }); });
      show();
      area.append(grid, info, left);
    },
  };

  root.DuelCore = { RULES: R, wellFormed, score, timingError, timingX, format, games };
  if (typeof module !== 'undefined') module.exports = root.DuelCore; // node로 공통 사례 검사
})(typeof window !== 'undefined' ? window : globalThis);
