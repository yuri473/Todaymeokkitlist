/*
 * 게임 공용 코어 (명세 §6): 계산과 그리기.
 * 방 화면(room.js)과 독립 페이지(standalone.js)가 같은 파일을 쓴다.
 * 서버·DB·네트워크에 의존하지 않아 file:// 에서도 동작한다.
 * 방 화면에서는 승자를 서버가 정하고, 여기서는 그 결과를 그대로 재생만 한다.
 */
(function (global) {
  'use strict';

  const COLORS = ['#ff6b35', '#2f81f7', '#2da44e', '#bf3989', '#d4a72c', '#8250df', '#1b7c83', '#cf222e',
    '#6e7781', '#e16f24', '#0969da', '#1a7f37'];

  // ------------------------------------------------------------ 난수·계산

  /** 0 이상 bound 미만의 균등 정수 (CSPRNG, 모듈로 편향 제거). 독립 모드용. */
  function randInt(bound) {
    const max = Math.floor(0x100000000 / bound) * bound;
    const buf = new Uint32Array(1);
    do { global.crypto.getRandomValues(buf); } while (buf[0] >= max);
    return buf[0] % bound;
  }

  /** slices: [{weight}] → 고른 인덱스 */
  function weightedPick(slices, rand) {
    const total = slices.reduce((s, x) => s + x.weight, 0);
    let r = (rand || randInt)(total);
    for (let i = 0; i < slices.length; i++) {
      if (r < slices[i].weight) return i;
      r -= slices[i].weight;
    }
    return slices.length - 1;
  }

  function shuffle(arr, rand) {
    const a = arr.slice();
    for (let i = a.length - 1; i > 0; i--) {
      const j = (rand || randInt)(i + 1);
      [a[i], a[j]] = [a[j], a[i]];
    }
    return a;
  }

  /** 서버(GameService.buildLadder)와 같은 규칙: 같은 높이에 붙은 가로선 없음. */
  function buildLadder(n, rand) {
    const levels = Math.max(6, Math.min(16, n * 2));
    const rungs = [];
    for (let level = 0; level < levels; level++) {
      let col = 0;
      while (col < n - 1) {
        if ((rand || randInt)(2) === 0) { rungs.push([level, col]); col += 2; } else col++;
      }
    }
    return { levels, rungs };
  }

  /** 출발 칸에서 내려가며 지나는 (level, col) 목록. 마지막 col이 도착. */
  function ladderPath(ladder, start) {
    const set = new Set(ladder.rungs.map((r) => r[0] + ':' + r[1]));
    const steps = [{ level: -1, col: start }];
    let pos = start;
    for (let level = 0; level < ladder.levels; level++) {
      const from = pos;
      if (set.has(level + ':' + pos)) pos++;
      else if (set.has(level + ':' + (pos - 1))) pos--;
      steps.push({ level, from, col: pos });
    }
    return steps;
  }

  const errorMs = (elapsed) => Math.abs(elapsed - 5000);

  /** 작은 결정적 난수 (같은 시드 → 같은 연출). */
  function seeded(seedText) {
    let h = 2166136261;
    for (const ch of String(seedText)) { h ^= ch.charCodeAt(0); h = Math.imul(h, 16777619); }
    return () => { h ^= h << 13; h ^= h >>> 17; h ^= h << 5; return ((h >>> 0) % 10000) / 10000; };
  }

  const reducedMotion = () => global.matchMedia && global.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const easeOut = (t) => 1 - Math.pow(1 - t, 3);

  function setupCanvas(canvas, cssW, cssH) {
    const dpr = global.devicePixelRatio || 1;
    canvas.style.width = cssW + 'px';
    canvas.style.height = cssH + 'px';
    canvas.width = Math.round(cssW * dpr);
    canvas.height = Math.round(cssH * dpr);
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    return ctx;
  }

  function animate(durationMs, frame) {
    return new Promise((resolve) => {
      if (durationMs <= 0 || reducedMotion()) { frame(1); resolve(); return; }
      const t0 = performance.now();
      function tick(now) {
        // rAF 시각은 t0보다 조금 이를 수 있다 → 0–1로 제한
        const t = Math.max(0, Math.min(1, (now - t0) / durationMs));
        frame(t);
        if (t < 1) requestAnimationFrame(tick); else resolve();
      }
      requestAnimationFrame(tick);
    });
  }

  function fitText(ctx, text, maxW) {
    if (ctx.measureText(text).width <= maxW) return text;
    let s = text;
    while (s.length > 1 && ctx.measureText(s + '…').width > maxW) s = s.slice(0, -1);
    return s + '…';
  }

  // ------------------------------------------------------------ 룰렛

  /**
   * slices: [{label, weight}], winner: 인덱스. 가중치만큼 칸 크기, 위쪽 화살표가 승자 칸에서 멈춘다.
   */
  function roulette(canvas, slices, winner, opts) {
    const o = Object.assign({ size: 300, durationMs: 4000, seed: 'r' }, opts);
    const ctx = setupCanvas(canvas, o.size, o.size);
    const total = slices.reduce((s, x) => s + x.weight, 0);
    const c = o.size / 2, radius = c - 8;
    let acc = 0;
    const arcs = slices.map((s, i) => {
      const a0 = (acc / total) * Math.PI * 2; acc += s.weight;
      return { a0, a1: (acc / total) * Math.PI * 2, s, i };
    });
    const rnd = seeded(o.seed);
    const w = arcs[winner];
    const inside = w.a0 + (w.a1 - w.a0) * (0.2 + 0.6 * rnd());
    // 화살표(위, -90°)가 inside에 오도록 회전 각을 정한다
    const finalRot = Math.PI * 2 * 5 + (-Math.PI / 2 - inside);

    function draw(rot) {
      ctx.clearRect(0, 0, o.size, o.size);
      for (const a of arcs) {
        ctx.beginPath(); ctx.moveTo(c, c);
        ctx.arc(c, c, radius, a.a0 + rot, a.a1 + rot);
        ctx.closePath();
        ctx.fillStyle = COLORS[a.i % COLORS.length]; ctx.fill();
        ctx.strokeStyle = '#fff'; ctx.lineWidth = 2; ctx.stroke();
        const mid = (a.a0 + a.a1) / 2 + rot;
        const norm = ((mid % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2);
        const leftHalf = norm > Math.PI / 2 && norm < Math.PI * 1.5; // 왼쪽 반은 글자를 뒤집어 바로 읽히게
        ctx.save(); ctx.translate(c, c); ctx.rotate(leftHalf ? mid + Math.PI : mid);
        ctx.fillStyle = '#fff'; ctx.font = 'bold 14px system-ui, sans-serif'; ctx.textBaseline = 'middle';
        ctx.textAlign = leftHalf ? 'left' : 'right';
        const span = (a.a1 - a.a0) * radius * 0.6;
        if (span > 12) ctx.fillText(fitText(ctx, a.s.label, radius - 30), leftHalf ? -(radius - 12) : radius - 12, 0);
        ctx.restore();
      }
      ctx.beginPath(); ctx.arc(c, c, 18, 0, Math.PI * 2); ctx.fillStyle = '#fff'; ctx.fill();
      ctx.beginPath(); ctx.moveTo(c - 12, 2); ctx.lineTo(c + 12, 2); ctx.lineTo(c, 26); ctx.closePath();
      ctx.fillStyle = '#1f2328'; ctx.fill();
    }
    return animate(o.durationMs, (t) => draw(finalRot * easeOut(t)));
  }

  // ------------------------------------------------------------ 자동 핀볼

  /**
   * bins: [{label, weight}] 아래 칸 너비가 가중치 비례. 공은 자동으로 떨어져 winner 칸에 도착한다.
   * 연출 경로는 시드로 정해지고, 물리 프레임이 승자를 바꾸지 않는다.
   */
  function pinball(canvas, bins, winner, opts) {
    const o = Object.assign({ width: 320, height: 360, durationMs: 4000, seed: 'p' }, opts);
    const ctx = setupCanvas(canvas, o.width, o.height);
    const W = o.width, H = o.height, binTop = H - 60, rows = 8;
    const total = bins.reduce((s, x) => s + x.weight, 0);
    let acc = 0;
    const edges = bins.map((b) => { const x0 = (acc / total) * W; acc += b.weight; return [x0, (acc / total) * W]; });
    const rnd = seeded(o.seed);
    const target = edges[winner][0] + (edges[winner][1] - edges[winner][0]) * (0.3 + 0.4 * rnd());
    const pegs = [];
    for (let r = 0; r < rows; r++) {
      const y = 50 + r * ((binTop - 70) / rows);
      const count = 7 + (r % 2);
      for (let k = 0; k < count; k++) pegs.push({ x: (k + (r % 2 ? 0.5 : 1)) * (W / (count + 1)) + (r % 2 ? W / (count + 1) / 2 : 0), y });
    }
    // 각 줄에서의 공 위치: 목표로 점점 수렴 + 시드 흔들림
    const pts = [{ x: W / 2, y: 10 }];
    for (let r = 0; r < rows; r++) {
      const p = (r + 1) / rows;
      const jitter = (rnd() - 0.5) * W * 0.35 * (1 - p);
      pts.push({ x: Math.max(10, Math.min(W - 10, W / 2 + (target - W / 2) * p + jitter)), y: 50 + r * ((binTop - 70) / rows) + 12 });
    }
    pts.push({ x: target, y: binTop + 30 });

    function draw(t) {
      ctx.clearRect(0, 0, W, H);
      ctx.fillStyle = '#f6f8fa'; ctx.fillRect(0, 0, W, H);
      ctx.fillStyle = '#afb8c1';
      for (const p of pegs) { ctx.beginPath(); ctx.arc(p.x, p.y, 4, 0, Math.PI * 2); ctx.fill(); }
      bins.forEach((b, i) => {
        const [x0, x1] = edges[i];
        ctx.fillStyle = COLORS[i % COLORS.length]; ctx.globalAlpha = t >= 1 && i === winner ? 1 : 0.75;
        ctx.fillRect(x0 + 1, binTop, x1 - x0 - 2, H - binTop);
        ctx.globalAlpha = 1;
        ctx.save(); ctx.fillStyle = '#fff'; ctx.font = 'bold 12px system-ui, sans-serif'; ctx.textAlign = 'center';
        if (x1 - x0 > 18) ctx.fillText(fitText(ctx, b.label, x1 - x0 - 6), (x0 + x1) / 2, binTop + 34);
        ctx.restore();
      });
      // 공 위치: 구간 사이를 포물선처럼 보간
      const seg = Math.min(pts.length - 2, Math.floor(t * (pts.length - 1)));
      const local = t * (pts.length - 1) - seg;
      const a = pts[seg], b = pts[seg + 1];
      const x = a.x + (b.x - a.x) * local;
      const y = a.y + (b.y - a.y) * local * local;
      ctx.beginPath(); ctx.arc(x, y, 9, 0, Math.PI * 2); ctx.fillStyle = '#1f2328'; ctx.fill();
    }
    return animate(o.durationMs, (t) => draw(t));
  }

  // ------------------------------------------------------------ 사다리

  /**
   * container 안에 SVG 사다리를 그린다.
   * model: {slots, levels?, rungs?, bottoms?: [label], start?, picked?: 출발 번호 클릭 콜백}
   * rungs가 없으면 세로줄과 번호만(출발 선택 전). start가 있으면 경로를 따라가며 표시.
   */
  function ladder(container, model, opts) {
    const o = Object.assign({ durationMs: 4000, colWidth: 56, height: 320 }, opts);
    const n = model.slots;
    const W = Math.max(n * o.colWidth, 200), H = o.height, top = 36, bottom = H - 44;
    const NS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('viewBox', `0 0 ${W} ${H}`);
    svg.setAttribute('class', 'ladder-svg');
    svg.setAttribute('role', 'img');
    const x = (col) => (col + 0.5) * (W / n);
    const levels = model.levels || 8;
    const y = (level) => top + ((level + 1) / (levels + 1)) * (bottom - top);
    const add = (tag, attrs, text) => {
      const e = document.createElementNS(NS, tag);
      for (const [k, v] of Object.entries(attrs)) e.setAttribute(k, v);
      if (text !== undefined) e.textContent = text;
      svg.append(e); return e;
    };
    for (let i = 0; i < n; i++) {
      add('line', { x1: x(i), y1: top, x2: x(i), y2: bottom, stroke: '#57606a', 'stroke-width': 3 });
      const label = add('text', { x: x(i), y: top - 12, 'text-anchor': 'middle', 'font-size': 15, 'font-weight': 700, fill: '#1f2328' }, String(i + 1));
      if (model.onPick) {
        const hit = add('circle', { cx: x(i), cy: top - 17, r: 15, fill: 'transparent', stroke: '#ff6b35', 'stroke-width': 2, tabindex: 0, role: 'button', 'aria-label': String(i + 1), class: 'ladder-pick' });
        const pick = () => model.onPick(i + 1);
        hit.addEventListener('click', pick);
        hit.addEventListener('keydown', (e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); pick(); } });
        label.setAttribute('pointer-events', 'none');
      }
      if (model.bottoms) {
        add('text', { x: x(i), y: bottom + 24, 'text-anchor': 'middle', 'font-size': 12, fill: '#1f2328' },
          model.bottoms[i].length > 6 ? model.bottoms[i].slice(0, 6) + '…' : model.bottoms[i]);
      } else {
        add('text', { x: x(i), y: bottom + 24, 'text-anchor': 'middle', 'font-size': 14, fill: '#8c959f' }, '?');
      }
    }
    if (model.rungs) {
      for (const [level, col] of model.rungs) {
        add('line', { x1: x(col), y1: y(level), x2: x(col + 1), y2: y(level), stroke: '#57606a', 'stroke-width': 3 });
      }
    }
    container.replaceChildren(svg);
    if (model.start === undefined || model.start === null || !model.rungs) return Promise.resolve();

    // 경로 폴리라인을 만들어 길이만큼 그려 나간다
    const steps = ladderPath({ levels, rungs: model.rungs }, model.start);
    const pts = [[x(model.start), top]];
    for (const s of steps.slice(1)) {
      pts.push([x(s.from), y(s.level)]);
      if (s.col !== s.from) pts.push([x(s.col), y(s.level)]);
    }
    pts.push([x(steps[steps.length - 1].col), bottom]);
    const path = add('polyline', { points: pts.map((p) => p.join(',')).join(' '), fill: 'none', stroke: '#ff6b35', 'stroke-width': 6, 'stroke-linejoin': 'round', 'stroke-linecap': 'round' });
    const len = pts.slice(1).reduce((s, p, i) => s + Math.hypot(p[0] - pts[i][0], p[1] - pts[i][1]), 0);
    path.setAttribute('stroke-dasharray', String(len));
    return animate(o.durationMs, (t) => path.setAttribute('stroke-dashoffset', String(len * (1 - easeOut(t)))));
  }

  global.GameCore = { COLORS, randInt, weightedPick, shuffle, buildLadder, ladderPath, errorMs, roulette, pinball, ladder, reducedMotion };
})(window);
