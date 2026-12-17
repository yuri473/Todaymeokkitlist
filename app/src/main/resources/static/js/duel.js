// 메뉴 배틀 화면 (픽셀 아케이드). 서버 상태를 폴링해 그리고, 사용자 입력은 textContent로만 넣는다.
// 규칙·측정·제출 흐름은 이전 화면과 같고 그리는 방식만 바뀌었다.
(function () {
  'use strict';
  const $ = (id) => document.getElementById(id);
  const t = (k, v) => window.t(k, v);
  const POLL_MS = 800;
  const MAX_PLAYERS = 12; // DuelRoom.MAX_PLAYERS
  const SPR = '/img/arcade/sprites.svg';
  const GAMES = ['FIVE_SECONDS', 'REACTION', 'TIMING', 'NUMBERS'];
  const GAME_ICON = { FIVE_SECONDS: 'g-five', REACTION: 'g-reaction', TIMING: 'g-timing', NUMBERS: 'g-numbers' };
  // 한국어 조사 '로/으로'({ro}): 받침이 없거나 ㄹ 받침이면 '로'. 한글·숫자가 아니면 '(으)로'.
  function ro(word) {
    if (document.documentElement.lang !== 'ko') return ''; // 영어 문구에는 조사가 없다
    const ch = String(word || '').trim().slice(-1);
    const c = ch.charCodeAt(0);
    if (c >= 0xac00 && c <= 0xd7a3) { const j = (c - 0xac00) % 28; return j === 0 || j === 8 ? '로' : '으로'; }
    if (/[0-9]/.test(ch)) return '360'.includes(ch) ? '으로' : '로';
    return '(으)로';
  }
  const reduced = () => window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // ------------------------------------------------------------ 공통 조각
  function el(tag, cls, text) {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined && text !== null) e.textContent = text;
    return e;
  }
  function spr(name, cls) {
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('class', 'spr' + (cls ? ' ' + cls : ''));
    svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS(ns, 'use');
    use.setAttribute('href', SPR + '#' + name);
    svg.append(use);
    return svg;
  }
  function hue(name) {
    let h = 2166136261; // FNV-1a: 한글 이름도 12색에 고르게 퍼진다
    for (const ch of String(name || '')) h = Math.imul(h ^ ch.codePointAt(0), 16777619);
    h = Math.imul(h ^ (h >>> 16), 0x45d9f3b);
    h ^= h >>> 16;
    return (h >>> 0) % 12;
  }
  function avatar(name, small) {
    const a = el('span', 'av av-' + hue(name) + (small ? ' sm' : ''));
    a.setAttribute('aria-hidden', 'true');
    a.append(spr('avatar'));
    return a;
  }
  function paintAvatar(box, name) {
    box.className = box.className.replace(/\s?av-\d+/g, '') + ' av-' + hue(name);
  }
  // 음식 사진 칸: 사진이 없거나 못 받으면 중립 빈 접시만 남긴다
  function dish(box, photoId, src) {
    box.replaceChildren(spr('plate', 'plate'));
    box.classList.add('dish');
    box.classList.remove('has-img');
    const url = src || (photoId ? '/api/duels/photos/' + encodeURIComponent(photoId) : null);
    if (!url) return box;
    const img = document.createElement('img');
    img.alt = '';
    img.src = url;
    img.addEventListener('error', () => { img.remove(); box.classList.remove('has-img'); });
    box.classList.add('has-img');
    box.append(img);
    return box;
  }

  // 언어 바꾸기: 서버의 언어 쿠키(lang)를 바꾸고 이 화면을 다시 연다(방을 떠나지 않음)
  document.querySelectorAll('.lang-link[data-lang]').forEach((a) => a.addEventListener('click', (e) => {
    e.preventDefault();
    document.cookie = 'lang=' + encodeURIComponent(a.dataset.lang) + '; path=/; max-age=31536000; samesite=lax';
    location.reload();
  }));

  // ------------------------------------------------------------ 시작 화면: 제목 → 방법 → 플레이어 준비
  const entry = $('duel-entry');
  if (entry) {
    const steps = { '': 'step-title', '#mode': 'step-mode', '#ready': 'step-ready' };
    const joinError = !!$('code-error'); // 서버가 ?joinError일 때만 오류 문구를 그린다
    const openJoin = (open) => {
      $('join-form').hidden = !open;
      $('mode-join').setAttribute('aria-expanded', String(open));
      if (open) $('code').focus();
    };
    let first = true;
    const go = () => {
      let hash = location.hash in steps ? location.hash : '';
      if (!hash && joinError && first) { hash = '#mode'; history.replaceState(null, '', '#mode'); }
      for (const [h, id] of Object.entries(steps)) $(id).hidden = h !== hash;
      if (hash === '#mode' && joinError && first) { openJoin(true); $('code').setAttribute('aria-invalid', 'true'); }
      else if (hash && !first) {
        const head = $(steps[hash]).querySelector('h2');
        if (head) { head.tabIndex = -1; head.focus({ preventScroll: true }); }
      }
      first = false;
      window.scrollTo(0, 0);
    };
    window.addEventListener('hashchange', go);
    go();
    $('mode-join').addEventListener('click', () => openJoin($('join-form').hidden));

    const nick = $('nickname');
    const avBox = $('ready-avatar');
    const paint = () => paintAvatar(avBox, nick.value.trim() || '?');
    nick.addEventListener('input', paint);
    paint();
    const edit = () => { $('name-fixed').hidden = true; $('name-edit').hidden = false; nick.focus(); nick.select(); };
    $('name-change').addEventListener('click', edit);
    $('create-form').addEventListener('submit', async (e) => {
      e.preventDefault();
      const err = $('nickname-error');
      err.hidden = true;
      nick.removeAttribute('aria-invalid');
      try {
        const { data } = await Api.post('/api/duels', { nickname: nick.value });
        location.href = '/duels/' + data.code;
      } catch (ex) {
        if (!$('name-fixed').hidden) edit();
        err.textContent = ex.message;
        err.hidden = false;
        nick.setAttribute('aria-invalid', 'true');
      }
    });
  }

  const main = $('duel');
  if (!main) return;

  // ------------------------------------------------------------ 방
  const code = main.dataset.code;
  const base = '/api/duels/' + code;
  const views = ['loading-view', 'join-view', 'gone-view', 'lobby-view', 'shop-view', 'stage-view', 'result-view'];
  const HUD_VIEWS = ['lobby-view', 'shop-view', 'stage-view', 'result-view'];
  let state = null;
  let syncedAt = 0;            // 마지막 상태를 받은 performance.now()
  let rttHalf = 0;
  let playing = false;         // 조작 화면이 떠 있는 동안에는 무대를 다시 그리지 않는다
  let myResult = null;         // 내 화면에서 계산한 기록(서버 확정 전 표시용)
  let myReason = null;         // 내 기록이 없을 때 이유(내 화면에서만 앎)
  let pollTimer = null;
  let countdownTimer = null;
  let shopOpen = false;
  let current = 'loading-view';
  let wasOffline = false;

  function show(id) {
    views.forEach((v) => { $(v).hidden = v !== id; });
    $('hud').hidden = !HUD_VIEWS.includes(id);
    if (id !== current) window.scrollTo(0, 0);
    current = id;
  }
  function hud(title) {
    $('hud-title').textContent = title || '';
    $('hud-count').textContent = state && state.players ? t('arcade.full', { n: state.players.length, max: MAX_PLAYERS }) : '';
  }

  function toast(msg) {
    const box = $('toast');
    box.textContent = msg;
    box.hidden = false;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { box.hidden = true; }, 2600);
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
      if (wasOffline) toast(t('arcade.online'));
      wasOffline = false;
    } catch (ex) {
      $('offline').hidden = false;
      wasOffline = true;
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
    if (!s) return;
    if (!s.me) {
      if (s.phase !== 'LOBBY') return gone('started');
      $('join-title').textContent = t('arcade.join.title', { name: s.hostName || '' });
      return show('join-view');
    }
    if (s.phase !== 'LOBBY' && shopOpen) { shopOpen = false; if (history.state && history.state.shop) history.back(); }
    if (s.phase === 'LOBBY') {
      playing = false; myResult = null; myReason = null;
      renderLobby(s);
      if (shopOpen) renderShop(s);
      return;
    }
    if (s.phase === 'RESULT') { playing = false; return renderResult(s); }
    renderStage(s);
  }

  // ------------------------------------------------------------ 플레이어 준비 (초대 링크로 바로 들어옴)
  const joinNick = $('join-nickname');
  const joinPaint = () => paintAvatar($('join-avatar'), joinNick.value.trim() || '?');
  joinNick.addEventListener('input', joinPaint);
  joinPaint();
  const joinEdit = () => { $('join-fixed').hidden = true; $('join-edit').hidden = false; joinNick.focus(); joinNick.select(); };
  $('join-change').addEventListener('click', joinEdit);
  $('join-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    $('join-error').hidden = true;
    joinNick.removeAttribute('aria-invalid');
    try {
      await call('post', '/players', { nickname: joinNick.value });
    } catch (ex) {
      if (ex.code === 'DUEL_STARTED') return gone('started');
      if (ex.code === 'DUEL_FULL') return gone('full');
      if (!$('join-fixed').hidden) joinEdit();
      $('join-error').textContent = ex.message;
      $('join-error').hidden = false;
      joinNick.setAttribute('aria-invalid', 'true');
    }
  });

  // ------------------------------------------------------------ 대기실
  function pickOf(s, nickname) {
    return s.candidates.find((c) => c.cheerers.includes(nickname));
  }

  function fighter(s, c, side) {
    const mine = c.id === s.me.cheer;
    const b = el('button', 'px fighter' + (side ? ' ' + side : ''));
    b.type = 'button';
    b.setAttribute('aria-pressed', String(mine));
    b.setAttribute('aria-label', c.name + ', ' + t('duel.cheers', { n: c.cheers }) + (mine ? ', ' + t('arcade.myPick') : ''));
    if (mine) b.append(el('span', 'ribbon', t('arcade.myPick')));
    b.append(dish(el('span'), c.photo));
    b.append(el('span', 'name', c.name));
    const count = el('span', 'count');
    count.append(spr('star'), t('duel.cheers', { n: c.cheers }));
    b.append(count);
    const fans = el('span', 'fans');
    c.cheerers.slice(0, 5).forEach((who) => fans.append(avatar(who, true)));
    if (c.cheerers.length > 5) fans.append(el('span', 'more', '+' + (c.cheerers.length - 5)));
    b.append(fans);
    if (!mine) b.append(el('span', 'tap-hint', t('arcade.tapCheer')));
    b.addEventListener('click', () => { if (!mine) cheer({ candidateId: c.id }); });
    return b;
  }

  let arenaKey = null;
  function renderLobby(s) {
    if (!shopOpen) { show('lobby-view'); hud(t('arcade.hud.lobby')); }
    const cands = s.candidates;
    $('arena-count').textContent = cands.length ? t('arcade.arena.count', { n: cands.length }) : '';
    const meReady = s.me.cheer !== null && s.me.cheer !== undefined;
    $('cheer-hint').hidden = !cands.length || meReady; // 고른 뒤에는 필요 없는 안내
    $('add-open-label').textContent = meReady ? t('arcade.pickOther') : addOpenLabel;

    const grid = $('cheer-grid');
    grid.replaceChildren();
    if (!cands.length) {
      grid.className = 'arena-stage';
      const empty = el('div', 'arena-empty');
      empty.append(spr('plate'), el('p', 'display', t('arcade.arena.empty')), el('p', 'lead', t('arcade.arena.emptyLead')));
      grid.append(empty);
    } else if (cands.length <= 2) {
      grid.className = 'arena-stage ' + (cands.length === 1 ? 'solo' : 'duo');
      grid.append(fighter(s, cands[0], 'left'), el('span', 'vs', 'VS'));
      if (cands[1]) grid.append(fighter(s, cands[1], 'right'));
      else {
        const add = el('button', 'fighter-empty right');
        add.type = 'button';
        add.append(el('span', 'q', '?'), el('span', '', t('arcade.arena.rival')));
        add.addEventListener('click', () => openShop(true));
        grid.append(add);
      }
    } else {
      grid.className = 'arena-stage many';
      cands.forEach((c) => grid.append(fighter(s, c)));
    }
    // 메뉴 구성이 바뀔 때만 등장 효과를 다시 튼다
    const key = cands.map((c) => c.id).join(',');
    const arena = $('arena');
    if (key !== arenaKey) {
      arena.classList.remove('enter');
      void arena.offsetWidth;
      arena.classList.add('enter');
      arenaKey = key;
    }

    const list = $('ready-list');
    list.replaceChildren();
    for (const p of s.players) {
      const me = p.id === s.me.id;
      const li = el('li', 'pl-row' + (me ? ' me' : ''));
      const nm = el('span', 'pl-name');
      nm.append(el('b', '', p.nickname));
      if (p.host) { const tag = el('span', 'tag'); tag.append(spr('crown'), t('duel.host')); nm.append(tag); }
      if (me) nm.append(el('span', 'tag me', t('duel.me')));
      const pick = pickOf(s, p.nickname);
      const menu = el('span', 'pl-menu' + (pick ? '' : ' picking'));
      if (pick) menu.append(spr('i-check'));
      menu.append(pick ? pick.name : t('arcade.picking'));
      nm.append(menu);
      li.append(avatar(p.nickname), nm);
      if (!p.online) li.append(el('span', 'chip off', t('duel.state.offline')));
      list.append(li);
    }
    $('invite-code').textContent = code.match(/.{1,4}/g).join(' ');

    // 시작 버튼과 '왜 아직 못 하는지'
    const ready = s.players.filter((p) => p.ready).length;
    const waiting = s.players.length - ready;
    const btn = $('start-btn');
    const plate = $('ready-summary');
    btn.hidden = !s.me.host;
    plate.classList.toggle('plate', !s.me.host);
    let reason;
    if (s.me.host) {
      if (ready < 2) { reason = t('arcade.why.needTwo', { r: ready }); btn.disabled = true; btn.textContent = t('arcade.startGame'); }
      else if (waiting > 0) {
        reason = t('arcade.why.waiting', { w: waiting }) + (meReady ? '' : ' ' + t('arcade.why.hostPick'));
        btn.disabled = false; btn.textContent = t('arcade.startWith', { n: ready });
      } else if (cands.length === 1) { reason = t('arcade.why.same'); btn.disabled = false; btn.textContent = t('arcade.startGame'); }
      else { reason = t('arcade.why.ready'); btn.disabled = false; btn.textContent = t('arcade.startGame'); }
    } else { // 참가자는 누를 수 없는 버튼 대신 대기 판만 본다
      reason = meReady ? t('arcade.why.guestWait', { name: s.hostName || '' }) : t('arcade.why.guestPick');
    }
    let icon = spr('star');
    if (!s.me.host && meReady) { icon = el('span', 'loader'); icon.setAttribute('aria-hidden', 'true'); icon.append(el('i'), el('i'), el('i')); }
    plate.replaceChildren(icon, el('span', '', reason));
  }

  async function cheer(body) {
    try { await call('post', '/cheer', body); return true; } catch (ex) { toast(ex.message); return false; }
  }

  // ------------------------------------------------------------ 메뉴 상점
  // 카탈로그 사진이 있는 대표 메뉴. 이름으로 응원하면 서버가 카탈로그 사진을 붙인다.
  const QUICK = [
    ['치킨', 'chicken-01'], ['피자', 'pizza-01'], ['햄버거', 'burger-01'], ['삼겹살', 'pork-belly-01'], ['초밥', 'sushi-01'],
    ['떡볶이', 'tteokbokki-01'], ['짜장면', 'jajangmyeon-01'], ['김치찌개', 'kimchi-stew-01'], ['마라탕', 'malatang-01'],
    ['돈가스', 'tonkatsu-01'], ['파스타', 'pasta-01'], ['라멘', 'ramen-01'], ['쌀국수', 'pho-01'], ['비빔밥', 'bibimbap-01'],
  ];
  const norm = (x) => String(x || '').replace(/\s+/g, '').toLowerCase();

  function openShop(open) {
    if (open === shopOpen) return;
    shopOpen = open;
    if (open) {
      $('add-name').value = '';
      $('add-error').hidden = true;
      $('add-name').removeAttribute('aria-invalid');
      resetPhotos();
      history.pushState({ shop: true }, '', '#shop');
      renderShop(state);
      $('add-name').focus();
    } else {
      if (history.state && history.state.shop) history.back();
      renderLobby(state);
      $('add-open').focus();
    }
  }
  window.addEventListener('popstate', () => { if (shopOpen) { shopOpen = false; if (state && state.me) render(); } });

  async function pickAndClose(body, name) {
    if (await cheer(body)) {
      toast(t('arcade.shop.picked', { name }));
      openShop(false);
    }
  }

  function shopItem(name, sub, pressed, fill, onPick) {
    const b = el('button', 'px item');
    b.type = 'button';
    b.setAttribute('aria-pressed', String(!!pressed));
    const box = el('span');
    fill(box);
    b.append(box, el('span', 'nm', name));
    if (sub) b.append(el('span', 'sub', sub));
    b.addEventListener('click', onPick);
    return b;
  }

  function renderShop(s) {
    show('shop-view');
    hud(t('arcade.hud.shop'));
    const raw = $('add-name').value.trim();
    const q = norm(raw);
    const room = $('room-shelf');
    room.replaceChildren();
    const inRoom = s.candidates.filter((c) => !q || norm(c.name).includes(q));
    for (const c of inRoom) {
      const mine = c.id === s.me.cheer;
      room.append(shopItem(c.name, mine ? t('arcade.shop.current') : t('duel.cheers', { n: c.cheers }), mine,
        (box) => dish(box, c.photo), () => { if (mine) openShop(false); else pickAndClose({ candidateId: c.id }, c.name); }));
    }
    $('room-shelf-box').hidden = !inRoom.length;
    const taken = new Set(s.candidates.map((c) => norm(c.name)));
    const quick = $('quick-shelf');
    quick.replaceChildren();
    const quickShown = QUICK.filter(([name]) => !taken.has(norm(name)) && (!q || norm(name).includes(q)));
    for (const [name, key] of quickShown) {
      quick.append(shopItem(name, null, false, (box) => dish(box, null, '/images/foods/' + key + '.webp'),
        () => pickAndClose({ name, photoId: null }, name)));
    }
    $('quick-shelf-box').hidden = !quickShown.length;
    // 입력한 이름이 이미 보이는 메뉴와 같으면 새로 추가하는 것처럼 보이지 않게 그 메뉴를 누르게 한다
    const exact = !!q && (inRoom.some((c) => norm(c.name) === q) || quickShown.some(([name]) => norm(name) === q));
    $('direct-box').hidden = !raw || exact;
    $('add-submit').textContent = raw ? t('arcade.shop.addName', { name: raw, ro: ro(raw) }) : addLabel;
    const empty = $('shop-empty');
    empty.hidden = !raw || (!exact && (inRoom.length > 0 || quickShown.length > 0));
    if (!empty.hidden) empty.textContent = exact ? t('arcade.shop.below') : t('arcade.shop.empty', { q: raw });
  }

  // ---- 사진 고르기 (직접 추가)
  let photoSeq = 0;
  let photoTimer = null;
  const photoNone = $('photo-empty').textContent;
  const addLabel = $('add-submit').textContent; // 서버가 그린 '이 메뉴로 할래요'
  const addOpenLabel = $('add-open-label').textContent; // 서버가 그린 '메뉴 고르기'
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
    const box = el('span', 'ph');
    fill(box, label, input);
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
    for (let i = 0; i < 4; i++) picker.append(photoOption('', '', (box, label, input) => { input.disabled = true; box.setAttribute('aria-hidden', 'true'); }));
    const empty = $('photo-empty');
    const loader = el('span', 'loader');
    loader.append(el('i'), el('i'), el('i'));
    empty.replaceChildren(loader, el('span', '', t('arcade.shop.photoLoading')));
    empty.hidden = false;
    $('photo-box').hidden = false;
    let found = [];
    let enabled = true;
    let failed = null;
    try {
      const { data } = await Api.get(base + '/photos?q=' + encodeURIComponent(q));
      enabled = data.enabled;
      found = data.photos || [];
    } catch (e) { found = []; failed = e.status === 429 ? 'limit' : 'error'; }
    if (seq !== photoSeq) return; // 더 새 검색이 있으면 버린다
    picker.removeAttribute('aria-busy');
    picker.replaceChildren();
    if (!enabled) { $('photo-box').hidden = true; return; } // 사진 검색을 켜지 않은 서버
    if (!found.length) {
      empty.textContent = failed ? t('arcade.shop.' + failed) : photoNone;
      $('photo-source').textContent = '';
      return;
    }
    empty.hidden = true;
    for (const f of found) {
      picker.append(photoOption(f.id, f.source, (box, label) => {
        const img = document.createElement('img');
        img.alt = t('duel.photo.alt', { site: f.source || '' });
        img.src = '/api/duels/photos/' + encodeURIComponent(f.id);
        img.addEventListener('error', () => { label.remove(); showSource(); });
        box.append(img);
      }));
    }
    picker.append(photoOption('', '', (box) => { box.append(el('span', '', t('duel.photo.skip'))); }));
    picker.querySelector('input').checked = true;
    showSource();
  }
  $('photo-picker').addEventListener('change', showSource);
  $('add-name').addEventListener('input', () => {
    clearTimeout(photoTimer);
    $('add-error').hidden = true;
    $('add-name').removeAttribute('aria-invalid');
    if (state && shopOpen) renderShop(state);
    const q = $('add-name').value.trim();
    if (!q) { resetPhotos(); return; }
    photoTimer = setTimeout(() => searchPhotos(q), 450);
  });
  $('add-open').addEventListener('click', () => openShop(true));
  $('add-cancel').addEventListener('click', () => openShop(false));
  $('add-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const name = $('add-name').value.trim();
    try {
      // 고른 사진 번호, '사진 없이'는 빈 문자열, 아직 사진 후보가 없으면 null(카탈로그 메뉴면 서버가 카탈로그 사진을 붙인다)
      const picked = document.querySelector('#photo-picker input:checked');
      await call('post', '/cheer', { name: $('add-name').value, photoId: picked ? picked.value : null });
      toast(t('arcade.shop.picked', { name }));
      openShop(false);
    } catch (ex) {
      $('add-error').textContent = ex.message;
      $('add-error').hidden = false;
      $('add-name').setAttribute('aria-invalid', 'true');
      $('add-name').focus();
    }
  });

  // ------------------------------------------------------------ 시작·나가기
  async function start(confirm) {
    try {
      await call('post', '/start', { confirm });
    } catch (ex) {
      if (ex.code === 'DUEL_CONFIRM_EARLY') {
        const ready = state.players.filter((p) => p.ready);
        const waiting = state.players.filter((p) => !p.ready).map((p) => p.nickname);
        $('early-title').textContent = t('duel.early.title', { n: ready.length });
        $('early-lead').textContent = t('duel.early.lead', { names: waiting.join(', ') });
        $('early-dialog').showModal();
      } else toast(ex.message);
    }
  }
  $('start-btn').addEventListener('click', () => start(false));
  $('early-wait').addEventListener('click', () => $('early-dialog').close());
  $('early-go').addEventListener('click', () => { $('early-dialog').close(); start(true); });
  $('leave-stay').addEventListener('click', () => $('leave-dialog').close());
  $('lock-stay').addEventListener('click', () => $('lock-dialog').close());
  $('leave-btn').addEventListener('click', async () => {
    try { await Api.post(base + '/leave'); location.href = '/duels'; } catch (ex) { $('leave-dialog').close(); toast(ex.message); }
  });
  $('hud-back').addEventListener('click', () => {
    if (current === 'shop-view') return openShop(false);
    if (current === 'lobby-view') return $('leave-dialog').showModal();
    if (current === 'result-view') { location.href = '/'; return; }
    $('lock-dialog').showModal(); // 게임 중에는 서버가 나가기를 받지 않는다
  });
  $('copy-code').addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(code); toast(t('arcade.codeCopied')); } catch (e) { toast(code); }
  });
  $('copy-link').addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(location.origin + '/duels/' + code); toast(t('duel.copied')); } catch (e) { toast(location.origin + '/duels/' + code); }
  });

  // ------------------------------------------------------------ 무대 (종목 뽑기·카운트다운·플레이·대기)
  function myCheer(s) {
    return s.candidates.find((x) => x.id === s.me.cheer) || { name: '' };
  }

  function resetStage() {
    ['slot', 'slot-light', 'game-badge', 'pips', 'pip-label', 'my-cheer', 'others-card'].forEach((id) => { $(id).hidden = true; });
    $('reveal-text').className = 'reveal-text';
    $('play-area').replaceChildren();
    clearInterval(countdownTimer);
  }
  function stageText(kicker, name, rule, note) {
    $('stage-kicker').textContent = kicker || '';
    $('stage-name').textContent = name || '';
    $('stage-name').hidden = !name;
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
  function badge(icon) {
    $('game-badge-use').setAttribute('href', SPR + '#' + (GAME_ICON[icon] || icon));
    $('game-badge').hidden = false;
  }
  function pips(on, total, label) {
    const box = $('pips');
    box.replaceChildren();
    for (let i = 0; i < total; i++) box.append(el('i', i < on ? 'on' : ''));
    box.hidden = false;
    $('pip-label').textContent = label;
    $('pip-label').hidden = false;
  }
  function showMyCheer(s) {
    const c = myCheer(s);
    $('my-cheer').hidden = false;
    $('my-cheer-name').textContent = c.name;
    dish($('my-cheer-photo'), c.photo);
  }

  function renderOthers(s) {
    const card = $('others-card');
    const r = s.round;
    if (!r) { card.hidden = true; return; }
    const list = $('others-list');
    list.replaceChildren();
    for (const p of r.players) {
      if (p.id === s.me.id) continue;
      const st = !p.online && p.state !== 'SUBMITTED' ? ['off', t('duel.state.offline')]
        : p.state === 'SUBMITTED' ? ['ok', t('duel.state.submitted')]
        : p.state === 'PLAYING' ? ['live', t('duel.state.playing')]
        : p.state === 'READY' ? ['ok', t('duel.state.ready')] : ['wait', t('duel.state.waiting')];
      const li = el('li');
      li.append(avatar(p.nickname, true), el('b', '', p.nickname), el('span', 'chip ' + st[0], st[1]));
      list.append(li);
    }
    card.hidden = !list.children.length;
  }

  // 종목 뽑기 슬롯: 판마다 한 번만 돌린다. 도는 동안 폴링으로 다시 그려도 처음부터 다시 돌지 않는다.
  let spunKey = '';
  let spinEnd = 0;
  function spin(game, key) {
    if (key !== spunKey) {
      spunKey = key;
      const reel = $('reel');
      reel.replaceChildren();
      const order = [];
      const from = (GAMES.indexOf(game) + 1) % 4;
      for (let i = 0; i < 12; i++) order.push(GAMES[(from + i) % 4]);
      order.push(game);
      order.forEach((g) => { const cell = el('span'); cell.append(spr(GAME_ICON[g])); reel.append(cell); });
      reel.style.setProperty('--stop', String(order.length - 1)); // CSP: CSSOM으로만 바꾼다
      const slot = $('slot');
      slot.classList.remove('spin');
      if (reduced()) { spinEnd = 0; return false; }
      void slot.offsetWidth;
      slot.classList.add('spin');
      spinEnd = performance.now() + 1700;
      setTimeout(() => { if (state && state.phase === 'REVEAL' && !playing) { lastKey = ''; render(); } }, 1750);
    }
    return performance.now() < spinEnd;
  }

  function renderStage(s) {
    show('stage-view');
    if (playing) return;
    const r = s.round;
    const inRound = r && r.mine;
    resetStage();
    stageButton('');

    if (s.phase === 'TIE') {
      hud(t('arcade.hud.battle'));
      const names = s.tied.map((p) => t('duel.tie.who', { name: p.nickname, menu: p.menu })).join(', ');
      stageText(t('duel.tie.kicker'), t('duel.tie.title'), t('duel.tie.lead', { names }),
        t('duel.tie.count', { n: s.rematch.done + 1, max: s.rematch.max }));
      badge('crown');
      const list = el('ul', 'wait-list');
      for (const p of s.tied) {
        const li = el('li');
        li.append(avatar(p.nickname, true), el('b', '', p.nickname), el('span', 'chip ok', p.menu));
        list.append(li);
      }
      $('play-area').append(list);
      const mine = s.tied.some((p) => p.id === s.me.id);
      stageButton(mine || s.me.host ? t('duel.tie.start') : '', () => call('post', '/rematch').catch((ex) => toast(ex.message)));
      if (!mine) $('stage-note').textContent = t('duel.tie.othersWait');
      return;
    }
    hud(r.kind === 'RETRY' ? t('duel.retry.kicker')
      : r.kind === 'REMATCH' ? t('duel.rematch.kicker', { n: s.rematch.done, max: s.rematch.max }) : t('arcade.hud.battle'));
    if (!inRound) { // 이번 판에 참여하지 않음(조기 마감 미준비자, 재대결 제외자)
      badge(r.game);
      stageText(t('duel.game.' + r.game), t('duel.spectate.title'), t('duel.spectate.lead'), '');
      renderOthers(s);
      return;
    }

    if (s.phase === 'REVEAL') {
      // 다시 하기·재대결 표시는 HUD가 맡는다
      const kicker = r.kind === 'RETRY' ? t('duel.game.' + r.game) : t('arcade.reveal.title');
      const name = r.kind === 'RETRY' ? t('duel.retry.title') : t('duel.game.' + r.game);
      const rule = (r.kind === 'RETRY' ? t('duel.retry.lead') + ' ' : '') + t('duel.rule.' + r.game);
      stageText(kicker, name, rule, t('arcade.reveal.auto'));
      const spinning = r.kind !== 'RETRY' && spin(r.game, r.kind + r.number + r.game);
      if (spinning) {
        $('slot').hidden = false;
        $('slot-light').hidden = false;
        $('reveal-text').classList.add('wait-spin');
        $('stage-note').textContent = '';
        return;
      }
      badge(r.game);
      $('reveal-text').classList.add('show');
      showMyCheer(s);
      pips(r.readyCount, r.playerCount, t('arcade.reveal.ready', { r: r.readyCount, n: r.playerCount }));
      stageButton(r.mine.ready ? t('duel.reveal.waiting') : t('duel.reveal.ready'),
        () => call('post', '/ready').catch((ex) => toast(ex.message)), r.mine.ready);
      renderOthers(s);
      return;
    }
    // PLAYING
    if (r.mine.submitted || r.mine.begun) {
      // 제출 후 대기. 시작만 하고 새로고침했다면 기회는 이미 썼으므로 빈 기록으로 마무리한다.
      if (!r.mine.submitted) { call('post', '/submit', { taps: [] }).catch(() => {}); }
      const value = r.mine.submitted ? r.mine.score : null;
      const shownValue = value !== null && value !== undefined ? value : myResult;
      const formatted = r.mine.rejected ? null : DuelCore.format(DuelCore.RULES.UNIT[r.game], shownValue, t);
      badge(r.game);
      stageText(t('arcade.recorded'), t('duel.game.' + r.game), t('duel.submitted.lead'), t('arcade.timeoutNote'));
      const rec = el('div', 'my-record');
      rec.append(el('small', '', t('arcade.mine')),
        el('b', formatted ? '' : 'none', r.mine.rejected ? t('duel.record.rejected') : (formatted || t('duel.record.none'))));
      const why = r.mine.rejected ? t('arcade.why.rejected') : (!formatted && myReason ? t('arcade.why.' + myReason) : '');
      if (why) rec.append(el('span', 'why', why));
      $('play-area').append(rec);
      const done = r.players.filter((p) => p.state === 'SUBMITTED').length;
      pips(done, r.players.length, t('arcade.done', { d: done, n: r.players.length }));
      renderOthers(s);
      return;
    }
    runCountdown(s);
  }

  function runCountdown(s) {
    const r = s.round;
    badge(r.game);
    stageText(t('duel.countdown.kicker'), t('duel.game.' + r.game), t('duel.rule.' + r.game), t('duel.oneChance'));
    const area = $('play-area');
    const cd = el('div', 'countdown');
    cd.setAttribute('aria-live', 'assertive');
    area.append(cd);
    const startAt = syncedAt + r.startsInMs - rttHalf; // 서버 기준 시작 시각을 내 시계로
    clearInterval(countdownTimer);
    const tick = () => {
      const left = startAt - performance.now();
      if (left > 0) {
        const n = String(Math.ceil(left / 1000));
        if (cd.textContent !== n) { cd.textContent = n; cd.classList.remove('tick'); void cd.offsetWidth; cd.classList.add('tick'); }
        return;
      }
      clearInterval(countdownTimer);
      begin(r.game);
    };
    countdownTimer = setInterval(tick, 50);
    tick();
  }

  function reasonOf(game, taps, value) {
    if (value !== null && value !== undefined) return null;
    if (game === 'REACTION' && taps.length) return 'early';
    if (game === 'NUMBERS' && taps.length) return 'unfinished';
    return 'timeout';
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
    $('game-badge').hidden = true;
    stageText(t('duel.game.' + game), '', t('duel.play.' + game), '');
    DuelCore.games[game](area, params, t, async (taps) => {
      myResult = DuelCore.score(game, params, taps);
      myReason = reasonOf(game, taps, myResult);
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

  // ------------------------------------------------------------ 결과
  let resultKey = '';
  function renderResult(s) {
    show('result-view');
    hud(t('arcade.hud.result'));
    const box = $('winner');
    box.replaceChildren();
    const res = s.result;
    const key = JSON.stringify(res) + (s.played ? s.played.kind + s.played.game : '');
    if (res.type === 'UNDECIDED') {
      box.append(el('p', 'banner', t('arcade.undecided')), spr('plate', 'empty-plate'),
        el('p', 'win-menu', t('duel.result.undecided')), el('p', 'win-lead', t('duel.result.undecidedLead')));
    } else {
      if (res.type === 'WIN' && !reduced()) {
        const conf = el('div', 'confetti');
        conf.setAttribute('aria-hidden', 'true');
        for (let i = 0; i < 18; i++) {
          const bit = el('i');
          bit.style.setProperty('--l', ((i * 37) % 100) + '%');
          bit.style.setProperty('--d', ((i * 0.13) % 1.2).toFixed(2) + 's');
          conf.append(bit);
        }
        box.append(conf);
      }
      box.append(spr('crown', 'crown'));
      box.append(el('p', 'banner', res.type === 'SAME_MENU' ? t('arcade.same') : t('arcade.winner')));
      const frame = el('div', 'trophy-frame');
      frame.append(spr('laurel', 'laurel'), dish(el('span', 'win-dish'), res.photo), spr('laurel', 'laurel r'));
      box.append(frame, el('p', 'kicker', res.type === 'SAME_MENU' ? t('duel.result.same') : t('duel.result.win')), el('p', 'win-menu', res.menu));
      const lead = res.type === 'SAME_MENU' ? t('duel.result.sameLead') : winnerLead(s);
      if (lead) box.append(el('p', 'win-lead', lead));
    }
    if (key !== resultKey) { box.classList.remove('enter'); void box.offsetWidth; box.classList.add('enter'); resultKey = key; }

    const board = $('scoreboard');
    board.replaceChildren();
    const played = res.type === 'SAME_MENU' ? null : s.played;
    $('score-box').hidden = !played;
    $('win-rule').hidden = res.type !== 'WIN';
    if (!played) return;
    $('score-game').textContent = t('duel.game.' + played.game);
    let rank = 0, prev = null;
    played.rows.forEach((row, i) => {
      if (row.score !== null && row.score !== prev) { rank = i + 1; prev = row.score; }
      const li = el('li', 'rank-row' + (row.score === null ? ' none' : rank === 1 ? ' top' : '') + (row.id === s.me.id ? ' me' : ''));
      const rk = el('span', 'rk' + (row.score !== null && rank <= 3 ? ' r' + rank : ''), row.score === null ? '–' : String(rank));
      const who = el('span', 'who');
      who.append(el('b', '', row.nickname), el('span', '', row.menu));
      const rec = el('span', 'rec', row.rejected ? t('duel.record.rejected') : (DuelCore.format(played.unit, row.score, t) || t('duel.record.none')));
      li.append(rk, avatar(row.nickname), who, rec);
      board.append(li);
    });
  }

  function winnerLead(s) {
    const rows = s.played ? s.played.rows.filter((r) => r.score !== null) : [];
    if (!rows.length) return '';
    const best = rows[0].score;
    const names = rows.filter((r) => r.score === best).map((r) => r.nickname).join(', ');
    // 우승 이유만 짧게. 기록 숫자는 아래 순위에서 본다.
    if (rows.length === 1) return t('duel.result.winAlone', { names });
    return t('duel.result.why.' + s.played.game, { names });
  }

  $('again-btn').addEventListener('click', () => call('post', '/again').catch((ex) => toast(ex.message)));

  document.addEventListener('visibilitychange', () => { if (!document.hidden) poll(); });
  if (location.hash === '#shop') history.replaceState(null, '', location.pathname + location.search); // 새로고침하면 대기실부터
  poll();
})();
