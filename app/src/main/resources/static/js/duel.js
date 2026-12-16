// 메뉴 배틀 화면 (design/b-screens B1~B10). 서버 상태를 폴링해 그리고, 사용자 입력은 textContent로만 넣는다.
(function () {
  'use strict';
  const $ = (id) => document.getElementById(id);
  const t = (k, v) => window.t(k, v);
  const POLL_MS = 800;

  // ------------------------------------------------------------ 진입 화면 (B1)
  const createForm = $('create-form');
  if (createForm) {
    createForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const err = $('nickname-error');
      err.hidden = true;
      $('nickname').removeAttribute('aria-invalid');
      try {
        const { data } = await Api.post('/api/duels', { nickname: $('nickname').value });
        location.href = '/duels/' + data.code;
      } catch (ex) {
        err.textContent = ex.message;
        err.hidden = false;
        $('nickname').setAttribute('aria-invalid', 'true');
      }
    });
  }
  document.querySelectorAll('[data-food]').forEach((s) => window.FoodArt && FoodArt.decorate(s, s.dataset.food));

  const main = $('duel');
  if (!main) return;

  // ------------------------------------------------------------ 방
  const code = main.dataset.code;
  const base = '/api/duels/' + code;
  const views = ['join-view', 'gone-view', 'lobby-view', 'stage-view', 'result-view'];
  let state = null;
  let syncedAt = 0;            // 마지막 상태를 받은 performance.now()
  let rttHalf = 0;
  let playing = false;         // 조작 화면이 떠 있는 동안에는 무대를 다시 그리지 않는다
  let myResult = null;         // 내 화면에서 계산한 기록(서버 확정 전 표시용)
  let pollTimer = null;
  let countdownTimer = null;

  function show(id) { views.forEach((v) => { $(v).hidden = v !== id; }); }

  function toast(msg) {
    const el = $('toast');
    el.textContent = msg;
    el.hidden = false;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { el.hidden = true; }, 2500);
  }

  function initial(name) { return Array.from(name || '?')[0]; }

  // 음식 그림을 깔고, 고른 사진이 있으면 그 위에 올린다. 사진을 못 받으면 그림만 남긴다.
  function photo(span, name, photoId) {
    span.className = 'menu-photo';
    if (window.FoodArt) FoodArt.decorate(span, name);
    if (photoId) {
      const img = document.createElement('img');
      img.alt = '';
      img.src = '/api/duels/photos/' + encodeURIComponent(photoId);
      img.addEventListener('error', () => { img.remove(); span.classList.remove('has-img'); });
      span.classList.add('has-img');
      span.append(img);
    }
  }

  async function call(method, path, body) {
    try {
      const r = await Api[method](base + path, body);
      if (r.data && r.data.phase) apply(r.data, r.rtt, r.receivedAt);
      return r.data;
    } catch (ex) {
      if (ex.status === 404) { gone('notFound'); return null; }
      throw ex;
    }
  }

  async function poll() {
    clearTimeout(pollTimer);
    try {
      await call('get', '');
      $('offline').hidden = true;
    } catch (ex) {
      $('offline').hidden = false;
    }
    if (state || $('gone-view').hidden) pollTimer = setTimeout(poll, POLL_MS);
  }

  function gone(kind) {
    clearTimeout(pollTimer);
    $('gone-title').textContent = t('duel.gone.' + kind + '.title');
    $('gone-lead').textContent = t('duel.gone.' + kind + '.lead');
    show('gone-view');
    state = null;
  }

  let lastKey = '';
  function apply(s, rtt, receivedAt) {
    state = s;
    syncedAt = receivedAt || performance.now();
    rttHalf = (rtt || 0) / 2;
    // 남은 시간만 바뀐 응답이면 다시 그리지 않는다(포커스·카운트다운 유지)
    const key = JSON.stringify(Object.assign({}, s, { round: s.round && Object.assign({}, s.round, { startsInMs: 0, endsInMs: 0 }) }));
    if (key === lastKey) return;
    lastKey = key;
    render();
  }

  function render() {
    const s = state;
    if (!s.me) {
      if (s.phase !== 'LOBBY') return gone('started');
      $('join-title').textContent = t('duel.lobby.title', { name: s.hostName || '' });
      return show('join-view');
    }
    if (s.phase === 'LOBBY') { playing = false; myResult = null; return renderLobby(s); }
    if (s.phase === 'RESULT') { playing = false; return renderResult(s); }
    renderStage(s);
  }

  // ------------------------------------------------------------ 대기실 (B2·B3·B4)
  function renderLobby(s) {
    show('lobby-view');
    $('lobby-kicker').textContent = t('duel.lobby.kicker', { n: s.players.length });
    $('lobby-title').textContent = t('duel.lobby.title', { name: s.hostName || '' });
    $('invite-code').textContent = code.match(/.{1,4}/g).join(' ');

    const grid = $('cheer-grid');
    grid.querySelectorAll('.menu-card').forEach((c) => c.remove());
    const add = $('add-open');
    for (const c of s.candidates) {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'menu-card';
      b.setAttribute('aria-pressed', String(c.id === s.me.cheer));
      const ph = document.createElement('span');
      photo(ph, c.name, c.photo);
      ph.setAttribute('aria-hidden', 'true');
      const name = document.createElement('span');
      name.className = 'menu-name';
      name.textContent = c.name;
      const count = document.createElement('span');
      count.className = 'cheer-count';
      const faces = document.createElement('span');
      faces.className = 'faces';
      for (const who of c.cheerers.slice(0, 4)) {
        const i = document.createElement('i');
        if (who === s.me.nickname) { i.className = 'me'; i.textContent = t('duel.me'); } else i.textContent = initial(who);
        faces.append(i);
      }
      count.append(faces, t('duel.cheers', { n: c.cheers }));
      b.append(ph, name, count);
      b.addEventListener('click', () => cheer({ candidateId: c.id }));
      grid.insertBefore(b, add);
    }

    const list = $('ready-list');
    list.replaceChildren();
    for (const p of s.players) list.append(readyRow(p.nickname, p.nickname === s.me.nickname, p.host,
      p.ready ? ['ready', t('duel.state.cheered')] : (p.online ? ['wait', t('duel.state.choosing')] : ['off', t('duel.state.offline')])));

    const ready = s.players.filter((p) => p.ready).length;
    const waiting = s.players.length - ready;
    $('ready-summary').textContent = ready < 2 ? t('duel.needTwo') : t('duel.readySummary', { r: ready, w: waiting });
    const btn = $('start-btn');
    if (s.me.host) {
      btn.disabled = ready < 2;
      btn.textContent = waiting === 0 ? t('duel.start') : t('duel.startWith', { n: ready });
    } else {
      btn.disabled = true;
      btn.textContent = t('duel.waitHost');
    }
  }

  function readyRow(name, me, host, [cls, label]) {
    const li = document.createElement('li');
    const av = document.createElement('span');
    av.className = 'avatar' + (me ? ' me' : '');
    av.textContent = initial(name);
    const nm = document.createElement('span');
    nm.className = 'name';
    nm.textContent = name;
    if (host) {
      const tag = document.createElement('span');
      tag.className = 'tag host';
      tag.textContent = t('duel.host');
      nm.append(' ', tag);
    }
    const chip = document.createElement('span');
    chip.className = 'state-chip ' + cls;
    chip.textContent = label;
    li.append(av, nm, chip);
    return li;
  }

  async function cheer(body) {
    try { await call('post', '/cheer', body); } catch (ex) { toast(ex.message); }
  }

  function openSheet(open) {
    $('add-sheet').hidden = !open;
    $('add-scrim').hidden = !open;
    if (open) { $('add-name').value = ''; $('add-error').hidden = true; resetPhotos(); $('add-name').focus(); } else $('add-open').focus();
  }

  // ---- 사진 고르기 (B3)
  let photoSeq = 0;
  let photoTimer = null;
  function resetPhotos() {
    photoSeq++;
    clearTimeout(photoTimer);
    $('photo-box').hidden = true;
    $('photo-picker').replaceChildren();
    $('photo-source').textContent = '';
    $('photo-empty').hidden = true;
  }
  function photoOption(value, sourceText, fill) {
    const label = document.createElement('label');
    const input = document.createElement('input');
    input.type = 'radio';
    input.name = 'photo';
    input.value = value;
    input.dataset.source = sourceText || '';
    const box = document.createElement('span');
    box.className = 'menu-photo';
    fill(box, label);
    label.append(input, box);
    return label;
  }
  function showSource() {
    const picked = document.querySelector('#photo-picker input:checked');
    const src = picked && picked.dataset.source;
    $('photo-source').textContent = src ? t('duel.photo.source', { site: src }) : '';
  }
  async function searchPhotos(q) {
    const seq = ++photoSeq;
    const picker = $('photo-picker');
    picker.setAttribute('aria-busy', 'true');
    picker.replaceChildren();
    for (let i = 0; i < 3; i++) picker.append(photoOption('', '', (box, label) => { label.hidden = false; box.setAttribute('aria-hidden', 'true'); }));
    picker.querySelectorAll('input').forEach((i) => { i.disabled = true; });
    $('photo-empty').hidden = true;
    $('photo-box').hidden = false;
    let found = [];
    let enabled = true;
    try {
      const { data } = await Api.get(base + '/photos?q=' + encodeURIComponent(q));
      enabled = data.enabled;
      found = data.photos || [];
    } catch (e) { found = []; }
    if (seq !== photoSeq) return; // 더 새 검색이 있으면 버린다
    picker.removeAttribute('aria-busy');
    picker.replaceChildren();
    if (!enabled) { $('photo-box').hidden = true; return; } // 사진 검색을 켜지 않은 서버
    if (!found.length) { $('photo-empty').hidden = false; $('photo-source').textContent = ''; return; }
    for (const f of found) {
      picker.append(photoOption(f.id, f.source, (box, label) => {
        box.classList.add('has-img');
        const img = document.createElement('img');
        img.alt = t('duel.photo.alt', { site: f.source || '' });
        img.src = '/api/duels/photos/' + encodeURIComponent(f.id);
        img.addEventListener('error', () => { label.remove(); showSource(); });
        box.append(img);
      }));
    }
    picker.append(photoOption('', '', (box, label) => { label.className = 'skip'; box.textContent = t('duel.photo.skip'); }));
    picker.querySelector('input').checked = true;
    showSource();
  }
  $('photo-picker').addEventListener('change', showSource);
  $('add-name').addEventListener('input', () => {
    clearTimeout(photoTimer);
    const q = $('add-name').value.trim();
    if (!q) { resetPhotos(); return; }
    photoTimer = setTimeout(() => searchPhotos(q), 450);
  });
  $('add-open').addEventListener('click', () => openSheet(true));
  $('add-cancel').addEventListener('click', () => openSheet(false));
  $('add-scrim').addEventListener('click', () => openSheet(false));
  $('add-sheet').addEventListener('keydown', (e) => { if (e.key === 'Escape') openSheet(false); });
  $('add-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      // 고른 사진 번호, '사진 없이'는 빈 문자열, 아직 사진 후보가 없으면 null(카탈로그 메뉴면 서버가 카탈로그 사진을 붙인다)
      const picked = document.querySelector('#photo-picker input:checked');
      await call('post', '/cheer', { name: $('add-name').value, photoId: picked ? picked.value : null });
      openSheet(false);
    } catch (ex) {
      $('add-error').textContent = ex.message;
      $('add-error').hidden = false;
      $('add-name').setAttribute('aria-invalid', 'true');
    }
  });

  async function start(confirm) {
    try {
      await call('post', '/start', { confirm });
    } catch (ex) {
      if (ex.code === 'DUEL_CONFIRM_EARLY') {
        const ready = state.players.filter((p) => p.ready);
        const waiting = state.players.filter((p) => !p.ready).map((p) => p.nickname);
        $('early-title').textContent = t('duel.early.title', { n: ready.length });
        $('early-lead').textContent = t('duel.early.lead', { names: waiting.join(', ') });
        $('early-dialog').hidden = false; // .confirm이 display를 덮어써서 닫힌 dialog도 보이므로 hidden으로 함께 제어
        $('early-dialog').showModal();
      } else toast(ex.message);
    }
  }
  $('start-btn').addEventListener('click', () => start(false));
  $('early-dialog').addEventListener('close', () => { $('early-dialog').hidden = true; });
  $('early-wait').addEventListener('click', () => $('early-dialog').close());
  $('early-go').addEventListener('click', () => { $('early-dialog').close(); start(true); });
  $('leave-btn').addEventListener('click', async () => {
    try { await Api.post(base + '/leave'); location.href = '/duels'; } catch (ex) { toast(ex.message); }
  });
  $('copy-link').addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(location.origin + '/duels/' + code); toast(t('duel.copied')); } catch (e) { toast(location.origin + '/duels/' + code); }
  });

  $('join-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await call('post', '/players', { nickname: $('join-nickname').value });
    } catch (ex) {
      if (ex.code === 'DUEL_STARTED') return gone('started');
      if (ex.code === 'DUEL_FULL') return gone('full');
      $('join-error').textContent = ex.message;
      $('join-error').hidden = false;
      $('join-nickname').setAttribute('aria-invalid', 'true');
    }
  });

  // ------------------------------------------------------------ 무대 (B5·B6·B9·B10a)
  function myCheer(s) {
    return s.candidates.find((x) => x.id === s.me.cheer) || { name: '' };
  }

  function stageText(kicker, name, rule, note) {
    $('stage-kicker').textContent = kicker || '';
    $('stage-name').textContent = name || '';
    $('stage-rule').textContent = rule || '';
    $('stage-note').textContent = note || '';
  }

  function stageButton(label, onClick, disabled) {
    const b = $('stage-btn');
    if (!label) { b.hidden = true; return; }
    b.hidden = false;
    b.textContent = label;
    b.disabled = !!disabled;
    b.onclick = onClick;
  }

  function renderOthers(s) {
    const card = $('others-card');
    const r = s.round;
    if (!r) { card.hidden = true; return; }
    card.hidden = false;
    const list = $('others-list');
    list.replaceChildren();
    for (const p of r.players) {
      if (p.id === s.me.id) continue;
      const st = !p.online && p.state !== 'SUBMITTED' ? ['off', t('duel.state.offline')]
        : p.state === 'SUBMITTED' ? ['ready', t('duel.state.submitted')]
        : p.state === 'PLAYING' ? ['wait', t('duel.state.playing')]
        : p.state === 'READY' ? ['ready', t('duel.state.ready')] : ['wait', t('duel.state.waiting')];
      list.append(readyRow(p.nickname, false, false, st));
    }
  }

  function renderStage(s) {
    show('stage-view');
    if (playing) return;
    const r = s.round;
    const inRound = r && r.mine;
    $('play-area').replaceChildren();
    $('my-cheer').hidden = true;

    if (s.phase === 'TIE') {
      const names = s.tied.map((p) => t('duel.tie.who', { name: p.nickname, menu: p.menu })).join(', ');
      stageText(t('duel.tie.kicker'), t('duel.tie.title'), t('duel.tie.lead', { names }),
        t('duel.tie.count', { n: s.rematch.done + 1, max: s.rematch.max }));
      const mine = s.tied.some((p) => p.id === s.me.id);
      stageButton(mine || s.me.host ? t('duel.tie.start') : '', () => call('post', '/rematch').catch((ex) => toast(ex.message)));
      if (!mine) $('stage-note').textContent = t('duel.tie.othersWait');
      $('others-card').hidden = true;
      return;
    }
    if (!inRound) { // 이번 판에 참여하지 않음(조기 마감 미준비자, 재대결 제외자)
      stageText(t('duel.game.' + r.game), t('duel.spectate.title'), t('duel.spectate.lead'), '');
      stageButton('');
      renderOthers(s);
      return;
    }
    $('my-cheer').hidden = false;
    $('my-cheer-name').textContent = myCheer(s).name;
    photo($('my-cheer-photo'), myCheer(s).name, myCheer(s).photo);

    if (s.phase === 'REVEAL') {
      const kicker = r.kind === 'RETRY' ? t('duel.retry.kicker') : r.kind === 'REMATCH'
        ? t('duel.rematch.kicker', { n: s.rematch.done, max: s.rematch.max }) : t('duel.reveal.kicker');
      const name = r.kind === 'RETRY' ? t('duel.retry.title') : t('duel.game.' + r.game);
      const rule = (r.kind === 'RETRY' ? t('duel.retry.lead') + ' ' : '') + t('duel.rule.' + r.game);
      stageText(kicker, name, rule, t('duel.reveal.note', { r: r.readyCount, n: r.playerCount }));
      stageButton(r.mine.ready ? t('duel.reveal.waiting') : t('duel.reveal.ready'),
        () => call('post', '/ready').catch((ex) => toast(ex.message)), r.mine.ready);
      renderOthers(s);
      return;
    }
    // PLAYING
    if (r.mine.submitted || r.mine.begun) {
      // 제출 후 대기 (B6e). 시작만 하고 새로고침했다면 기회는 이미 썼으므로 빈 기록으로 마무리한다.
      if (!r.mine.submitted) { call('post', '/submit', { taps: [] }).catch(() => {}); }
      const value = r.mine.submitted ? r.mine.score : null;
      const shown = r.mine.rejected ? t('duel.record.rejected')
        : DuelCore.format(DuelCore.RULES.UNIT[r.game], value !== null && value !== undefined ? value : myResult, t) || t('duel.record.none');
      stageText(t('duel.game.' + r.game), shown, t('duel.submitted.lead'), '');
      stageButton(t('duel.submitted.button'), null, true);
      renderOthers(s);
      return;
    }
    stageButton('');
    $('others-card').hidden = true;
    runCountdown(s);
  }

  function runCountdown(s) {
    const r = s.round;
    stageText(t('duel.countdown.kicker'), t('duel.game.' + r.game), t('duel.rule.' + r.game), t('duel.oneChance'));
    const area = $('play-area');
    const cd = document.createElement('div');
    cd.className = 'countdown';
    cd.setAttribute('aria-live', 'assertive');
    area.append(cd);
    const startAt = syncedAt + r.startsInMs - rttHalf; // 서버 기준 시작 시각을 내 시계로
    clearInterval(countdownTimer);
    const tick = () => {
      const left = startAt - performance.now();
      if (left > 0) { cd.textContent = String(Math.ceil(left / 1000)); return; }
      clearInterval(countdownTimer);
      begin(r.game);
    };
    countdownTimer = setInterval(tick, 50);
    tick();
  }

  async function begin(game) {
    playing = true;
    let params;
    try {
      const res = await Api.post(base + '/begin');
      params = res.data;
    } catch (ex) {
      playing = false;
      toast(ex.message);
      return poll();
    }
    const area = $('play-area');
    area.replaceChildren();
    stageText(t('duel.game.' + game), '', t('duel.play.' + game), '');
    DuelCore.games[game](area, params, t, async (taps) => {
      myResult = DuelCore.score(game, params, taps);
      for (let i = 0; i < 3; i++) { // 연결이 잠깐 끊겨도 같은 기록을 다시 보낸다(서버는 첫 제출만 받음)
        try { await call('post', '/submit', { taps }); break; } catch (ex) {
          if (ex.status && ex.status < 500) { toast(ex.message); break; }
          await new Promise((ok) => setTimeout(ok, 700));
        }
      }
      playing = false;
      lastKey = '';
      render();
    });
  }

  // ------------------------------------------------------------ 결과 (B7·B8·B10b)
  function renderResult(s) {
    show('result-view');
    const box = $('winner');
    box.replaceChildren();
    const res = s.result;
    const p = (cls, text) => { const e = document.createElement('p'); e.className = cls; e.textContent = text; return e; };
    if (res.type === 'UNDECIDED') {
      const plate = document.createElement('span');
      plate.className = 'error-plate';
      plate.setAttribute('aria-hidden', 'true');
      plate.textContent = '🍽️';
      box.append(plate, p('final-menu', t('duel.result.undecided')), p('muted small', t('duel.result.undecidedLead')));
    } else {
      const ph = document.createElement('span');
      photo(ph, res.menu, res.photo);
      ph.setAttribute('aria-hidden', 'true');
      const lead = res.type === 'SAME_MENU' ? t('duel.result.sameLead') : winnerLead(s);
      box.append(p('muted', res.type === 'SAME_MENU' ? t('duel.result.same') : t('duel.result.win')), ph,
        p('final-menu', res.menu), p('muted small', lead));
    }
    const board = $('scoreboard');
    board.replaceChildren();
    const played = res.type === 'SAME_MENU' ? null : s.played;
    $('score-title').hidden = !played;
    if (!played) return;
    let rank = 0, prev = null;
    played.rows.forEach((row, i) => {
      if (row.score !== null && row.score !== prev) { rank = i + 1; prev = row.score; }
      const li = document.createElement('li');
      if (row.score === null) li.className = 'none'; else if (rank === 1) li.className = 'top';
      const rk = document.createElement('span'); rk.className = 'rank'; rk.textContent = row.score === null ? '–' : String(rank);
      const who = document.createElement('span'); who.className = 'who';
      const b = document.createElement('b'); b.textContent = row.nickname;
      const m = document.createElement('span'); m.className = 'small muted'; m.textContent = row.menu;
      who.append(b, m);
      const rec = document.createElement('span'); rec.className = 'rec';
      rec.textContent = row.rejected ? t('duel.record.rejected') : (DuelCore.format(played.unit, row.score, t) || t('duel.record.none'));
      li.append(rk, who, rec);
      board.append(li);
    });
  }

  function winnerLead(s) {
    const rows = s.played ? s.played.rows.filter((r) => r.score !== null) : [];
    if (!rows.length) return '';
    const best = rows[0].score;
    const names = rows.filter((r) => r.score === best).map((r) => r.nickname).join(', ');
    const next = rows.find((r) => r.score !== best);
    if (!next) return t('duel.result.winAlone', { names });
    return t('duel.result.winBy', { names, diff: DuelCore.format(s.played.unit, next.score - best, t) });
  }

  $('again-btn').addEventListener('click', () => call('post', '/again').catch((ex) => toast(ex.message)));

  document.addEventListener('visibilitychange', () => { if (!document.hidden) poll(); });
  poll();
})();
