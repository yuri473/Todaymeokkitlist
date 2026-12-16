// 방 진행 화면: 상태 폴링·heartbeat, 대기실, 1차 제안, 2차 제외, 3차 방법·다수결, 결과
(function () {
  const root = document.getElementById('room');
  const code = root.dataset.code;
  const minMembers = Number(root.dataset.minMembers || 2);
  const R = '/api/rooms/' + encodeURIComponent(code);
  const $ = (id) => document.getElementById(id);
  const EN = t('lang') === 'en';

  const POLL_MS = 3000;       // 일반 상태 3초
  const GAME_POLL_MS = 1000;  // 게임 진행 1초 (명세 §9)
  const HEARTBEAT_MS = 15000; // 명세 기본값
  const GAME_STATES = ['SUPPORT', 'LADDER_PICK', 'SKILL_READY', 'SKILL_PLAY', 'GAME_REVEAL'];
  const Core = window.GameCore;

  let view = null;
  let stageKey = null;        // 단계가 실제로 바뀔 때만 다시 그린다 (선택 중인 내용 보존)
  let polling = false;
  let busy = false;
  let pollTimer = null;
  let pollEvery = 0;
  let heartbeatTimer = null;
  let clockTimer = null;
  // 서버 시각 보정: 마지막 응답의 serverTime + 왕복 절반 + 그 뒤 흐른 시간
  let sync = { serverMs: Date.now(), receivedAt: performance.now(), rtt: 0 };
  const serverNow = () => sync.serverMs + sync.rtt / 2 + (performance.now() - sync.receivedAt);
  // 5초 게임: 이 화면이 본 경기 (startAt 기준)
  let five = null;
  let revealPlayed = null;

  // 단계별 로컬 선택 상태 (phaseId 기준)
  let editing = false;
  let draft = { phaseId: null, suggest: [], custom: [], dislikes: [], excludes: [], vetoStep: 'DISLIKE', majority: null, category: 'KOREAN' };

  // ------------------------------------------------------------ 작은 도우미

  function el(tag, attrs, ...children) {
    const e = document.createElement(tag);
    if (attrs) for (const [k, v] of Object.entries(attrs)) {
      if (v === null || v === undefined || v === false) continue;
      if (k === 'class') e.className = v;
      else if (k === 'text') e.textContent = v;
      else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
      else e.setAttribute(k, v === true ? '' : v);
    }
    for (const c of children) if (c !== null && c !== undefined) e.append(c);
    return e;
  }
  const button = (text, onclick, cls) => el('button', { type: 'button', class: 'btn ' + (cls || ''), text, onclick });
  const setStatus = (msg) => { $('status').textContent = msg || ''; };
  const menuName = (m) => (EN && m.nameEn) ? m.nameEn : m.name; // 사용자 입력 이름은 원문 그대로
  const menuById = (id) => view.menus.find((m) => m.id === id);
  const names = (ids) => ids.map((id) => { const m = menuById(id); return m ? menuName(m) : '?'; }).join(', ');

  // ------------------------------------------------------------ 공통 렌더링

  function render(v) {
    if (view && v.stateVersion < view.stateVersion) return;
    view = v;
    root.dataset.state = v.state;
    $('state-label').textContent = t('state.' + v.state);
    // 세 단계 막대: 지난 단계는 차콜, 지금 단계는 노랑 (글자 단계 표시와 함께 쓴다)
    const step = v.state === 'SUGGEST' ? 1 : v.state === 'VETO' ? 2 : ['LOBBY', 'CLOSED'].includes(v.state) ? 0 : 3;
    $('steps').hidden = step === 0;
    [...$('steps').children].forEach((s, i) => { s.className = i + 1 < step ? 'done' : i + 1 === step ? 'now' : ''; });
    $('room-title').textContent = v.title;
    document.title = v.title;
    $('member-count').textContent = t('members', { n: v.participantCount });
    renderMembers(v);
    $('claim-banner').hidden = !v.self.canClaimHost;

    const isLobbyHost = v.state === 'LOBBY' && v.self.host;
    $('settings').hidden = !isLobbyHost;
    if (isLobbyHost && document.activeElement !== $('title-input')) $('title-input').value = v.title;
    if (isLobbyHost) { renderCsvList(v); loadGroups(v); }

    const hasPhase = !!v.phase && ['SUGGEST', 'VETO', 'CHOOSE', 'MAJORITY', 'FAILED', 'REASONS', 'RECOMMEND'].includes(v.state);
    $('progress').hidden = !hasPhase;
    if (hasPhase) $('progress').textContent = t('progress', { done: v.submittedCount, total: v.participantCount });

    if (draft.phaseId !== v.phaseId) {
      editing = false;
      draft = { phaseId: v.phaseId, suggest: [], custom: [], dislikes: [], excludes: [], vetoStep: 'DISLIKE', majority: null, category: 'KOREAN' };
    }
    const g = v.game || {};
    const key = [v.state, v.phaseId, v.self.submitted, v.self.host, v.menus.length, v.myBallot && v.myBallot.method,
      v.state === 'LOBBY' ? v.participantCount >= minMembers : '',
      g.type, g.mySupport, g.myReady, g.readyCount > 0, g.startAt, g.hasRecord,
      g.ladder && g.ladder.start, g.reveal && g.reveal.winnerId].join('|');
    if (key !== stageKey) {
      stageKey = key;
      renderStage(v);
    }
    renderActions(v);
    updateGameCounters(v);
    adjustPolling(v);
  }

  function updateGameCounters(v) {
    const g = v.game;
    const c = $('game-counter');
    if (!g || !c) return;
    if (v.state === 'SUPPORT') c.textContent = t('support.count', { n: g.supporterCount, total: v.participantCount });
    else if (v.state === 'SKILL_READY') c.textContent = t('five.readyCount', { n: g.readyCount, total: g.supporterCount });
    else if (v.state === 'SKILL_PLAY') c.textContent = t('five.recorded', { n: g.recordedCount, total: g.playerCount });
  }

  function adjustPolling(v) {
    const want = GAME_STATES.includes(v.state) ? GAME_POLL_MS : POLL_MS;
    if (want !== pollEvery && !document.hidden && v.state !== 'CLOSED') startTimers(want);
  }

  /** data-deadline 요소에 남은 초를 서버 시각 기준으로 표시 */
  function tickClocks() {
    document.querySelectorAll('[data-deadline]').forEach((e) => {
      const left = Math.max(0, Math.ceil((Date.parse(e.dataset.deadline) - serverNow()) / 1000));
      e.textContent = t('support.left', { s: left });
    });
  }

  // ------------------------------------------------------------ CSV (방장·대기실)

  function renderCsvList(v) {
    const csv = v.menus.filter((m) => m.origin === 'CSV');
    $('csv-list-title').textContent = csv.length ? t('csv.list', { n: csv.length }) : '';
    const key = csv.map((m) => m.id).join(',');
    if ($('csv-list').dataset.key === key) return;
    $('csv-list').dataset.key = key;
    $('csv-list').replaceChildren(...csv.map((m) => el('li', { class: 'row' },
      el('span', { text: m.name + ' · ' + t('cat.' + m.category) }),
      el('button', { type: 'button', class: 'btn small', text: '✕', 'aria-label': t('csv.remove', { name: m.name }),
        onclick: () => act(async () => { await Api.del(R + '/menus/' + m.id); return Api.get(R); }, t('csv.removed')) }))));
  }

  // 내 메뉴 목록 선택: 로그인한 방장만 (게스트는 요청하지 않는다)
  let groupsLoaded = false;
  async function loadGroups(v) {
    const sel = $('group-select');
    if (root.dataset.account !== 'true') return;
    if (groupsLoaded) { if (document.activeElement !== sel) sel.value = v.groupId || ''; return; }
    groupsLoaded = true;
    try {
      const { data: groups } = await Api.get('/api/groups');
      if (!groups.length) return;
      sel.replaceChildren(el('option', { value: '', text: t('room.groupDefault') }),
        ...groups.map((g) => el('option', { value: g.id, text: g.name })));
      sel.value = v.groupId || '';
      $('group-field').hidden = false;
      sel.addEventListener('change', () => act(() => Api.put(R + '/settings', {
        title: $('title-input').value, groupId: sel.value || null, stateVersion: view && view.stateVersion }), t('saved')));
    } catch (e) { groupsLoaded = false; setStatus(e.message || t('error')); }
  }

  // 시안 C4: 성공은 초록 띠, 실패는 '몇 줄 때문에 아무것도 안 올렸는지' 띠 + 줄별 오류 목록 (전체 롤백)
  function csvBanner(kind, text) {
    const b = $('csv-banner');
    b.className = 'banner' + (kind ? ' ' + kind : '');
    b.textContent = text || '';
    b.hidden = !text;
  }

  async function uploadCsv(ev) {
    ev.preventDefault();
    const file = $('csv-file').files[0];
    $('csv-errors').replaceChildren();
    csvBanner(null, '');
    if (!file) { csvBanner('error', t('csv.choose')); return; }
    const form = new FormData();
    form.append('file', file);
    try {
      const { data } = await Api.post(R + '/menu-imports', form);
      $('csv-file').value = '';
      csvBanner('ok', t('csv.added', { n: data.added.length }));
      stageKey = null;
      render(data.room);
    } catch (e) {
      if (e.rows && e.rows.length) {
        csvBanner('error', t('csv.rejected', { n: e.rows.length }));
        $('csv-errors').replaceChildren(...e.rows.map((r) => el('li', {},
          el('span', { class: 'line', text: t('csv.line', r) }), el('span', { text: r.message }))));
      } else {
        csvBanner('error', e.message || t('error'));
      }
    }
  }

  function renderMembers(v) {
    const counts = {};
    v.members.forEach((m) => { counts[m.nickname] = (counts[m.nickname] || 0) + 1; });
    const showSubmit = !!v.phase && ['SUGGEST', 'VETO', 'CHOOSE', 'MAJORITY', 'FAILED', 'REASONS', 'RECOMMEND'].includes(v.state);
    const ul = $('members');
    ul.replaceChildren();
    for (const m of v.members) {
      ul.append(el('li', null,
        el('span', { class: 'dot ' + (m.online ? 'on' : 'off'), 'aria-label': m.online ? t('online') : t('offline') }),
        el('span', { class: 'name', text: m.nickname + (counts[m.nickname] > 1 ? ' #' + m.joinOrder : '') }),
        showSubmit && m.submitted ? el('span', { class: 'tag done', text: '✓' }) : null,
        m.host ? el('span', { class: 'tag host', text: t('host') }) : null,
        m.id === v.self.participantId ? el('span', { class: 'tag', text: t('you') }) : null));
    }
  }

  function renderStage(v) {
    const stage = $('stage');
    stage.replaceChildren();
    const fn = {
      LOBBY: stageLobby, SUGGEST: stageSuggest, NO_SUGGESTIONS: stageNoSuggest, VETO: stageVeto,
      CHOOSE: stageChoose, MAJORITY: stageMajority, CLOSED: stageClosed,
      FAILED: stageFailed, REASONS: stageReasons, RECOMMEND: stageRecommend,
      SUPPORT: stageSupport, LADDER_PICK: stageLadderPick, SKILL_READY: stageSkillReady,
      SKILL_PLAY: stageSkillPlay, GAME_REVEAL: stageReveal,
    }[v.state] || stageSupport;
    fn(stage, v);
  }

  /** 하단 고정 버튼 영역. 단계 화면이 정한 주 버튼 + 방장 조기 마감. */
  let primaryActions = [];
  function renderActions(v) {
    const bar = $('actions');
    bar.replaceChildren(...primaryActions);
    const canClose = v.self.host && v.phase && ['SUGGEST', 'VETO', 'CHOOSE', 'MAJORITY', 'FAILED', 'REASONS', 'RECOMMEND'].includes(v.state)
      && v.submittedCount >= 1 && v.submittedCount < v.participantCount;
    if (canClose) {
      bar.append(button(t('closeEarly'), () => {
        if (!confirm(t('closeEarlyConfirm', { n: v.participantCount - v.submittedCount }))) return;
        act(() => Api.post(R + '/phases/' + v.phaseId + '/close', { confirm: true }));
      }, 'block secondary'));
    }
  }
  function setActions(...buttons) {
    primaryActions = buttons.filter(Boolean);
    renderActions(view);
  }

  // ------------------------------------------------------------ 대기실

  function stageLobby(stage, v) {
    const hint = !v.self.host ? t('waitHost')
      : v.participantCount < minMembers ? t('startHint', { min: minMembers }) : t('readyToStart');
    stage.append(el('h2', { text: t('lobby.title') }), el('p', { class: 'muted', text: hint }),
      el('p', { class: 'invite-code', text: code }));
    if (v.self.host) {
      const start = button(t('start'), () => act(() => Api.post(R + '/start', { stateVersion: view.stateVersion })), 'primary block');
      start.disabled = v.participantCount < minMembers;
      setActions(start);
    } else setActions();
  }

  // 사진이 준비되기 전에는 음식 이모지와 접시 색(food-art.js)으로 표시한다. 이름을 경로 세그먼트로만 인코딩한다.
  function menuPhoto(m) {
    const placeholder = FoodArt.decorate(el('span', { class: 'menu-photo' }), m.name, m.category);
    const img = el('img', { alt: '', loading: 'lazy' });
    img.addEventListener('load', () => { placeholder.replaceChildren(img); placeholder.classList.add('has-img'); });
    img.addEventListener('error', () => { img.remove(); });
    if (m.origin !== 'CUSTOM' && m.origin !== 'CSV') {
      img.src = '/images/menus/' + encodeURIComponent(m.name) + '.webp';
    }
    return placeholder;
  }

  // ------------------------------------------------------------ 1차 후보 모으기

  function dismissedPast() {
    try { return new Set(JSON.parse(sessionStorage.getItem('past-dismissed-' + code) || '[]')); }
    catch (e) { return new Set(); }
  }

  // 기본 그리드 대분류 7개 (명세 §6.2, 전체 탭 없음). 그 밖의 탭은 실제 목록이 있을 때만 (명세 §7.1).
  const GRID_TABS = ['KOREAN', 'CHINESE', 'JAPANESE', 'WESTERN', 'BUNSIK', 'CHICKEN_BURGER', 'OTHER'];
  const EXTRA_TABS = { ADDED: ['CATALOG', 'CUSTOM'], CSV: ['CSV'], GROUP: ['GROUP'] };

  /** 탭 하나에 보일 메뉴: 대분류 탭은 카드(칸 순서), 나머지 탭은 해당 출처의 메뉴(방 순서). */
  function tabMenus(v, tab) {
    if (GRID_TABS.includes(tab)) {
      return v.menus.filter((m) => m.displayCategory === tab && m.slot != null).sort((a, b) => a.slot - b.slot);
    }
    return v.menus.filter((m) => EXTRA_TABS[tab].includes(m.origin));
  }

  /** 펼치기 후보 (펼치기 순서). 후보가 둘 이상인 계열만 펼친다 (명세 §6.5). */
  function expandOptions(v, m) {
    if (!m.family || m.expandOrder == null) return [];
    const options = v.menus.filter((x) => x.family === m.family && x.expandOrder != null)
      .sort((a, b) => a.expandOrder - b.expandOrder);
    return options.length > 1 ? options : [];
  }

  /** 메뉴가 보이는 위치: 그리드 카드(펼치기 후보면 그 계열 카드)의 탭, 아니면 출처 탭. */
  function homeOf(v, m) {
    if (m.slot != null) return { tab: m.displayCategory, card: m };
    if (m.expandOrder != null) {
      const card = v.menus.find((x) => x.family === m.family && x.slot != null);
      if (card) return { tab: card.displayCategory, card };
    }
    const tab = Object.keys(EXTRA_TABS).find((k) => EXTRA_TABS[k].includes(m.origin));
    return { tab: tab || 'ADDED', card: m };
  }

  function stageSuggest(stage, v) {
    if (v.self.submitted && !editing) {
      const mine = (v.myBallot && v.myBallot.menuIds) || [];
      stage.append(el('p', { text: mine.length ? t('suggest.mine', { list: names(mine) }) : t('suggest.mineNone') }),
        el('p', { class: 'muted', text: t('submittedWait') }));
      setActions(button(t('editBallot'), () => {
        draft.suggest = [...mine]; draft.custom = []; editing = true; stageKey = null; render(view);
      }, 'primary block'));
      return;
    }
    if (!GRID_TABS.includes(draft.category) && !EXTRA_TABS[draft.category]) draft.category = GRID_TABS[0];
    stage.append(el('p', { text: t('suggest.lead') }));

    const total = () => draft.suggest.length + draft.custom.length;
    const dismissed = dismissedPast();
    const tabs = el('div', { class: 'chips tabs', role: 'tablist', 'aria-label': t('suggest.tabs') });
    const grid = el('div', { class: 'menu-grid', role: 'tabpanel' });
    // 계열 펼치기: 화면 아래에서 올라오는 시트 (v1 시안). DOM은 카드 줄 바로 아래라 읽는 순서가 카드와 이어진다.
    const panel = el('section', { class: 'expand-panel sheet', hidden: true, role: 'dialog', 'aria-label': t('expand.title') });
    const scrim = el('div', { class: 'sheet-scrim', hidden: true, 'aria-hidden': 'true', onclick: () => closeFamily() });
    let sheetFor = null; // 지금 시트가 열린 계열 (처음 열릴 때만 포커스를 옮긴다)
    function closeFamily() {
      const back = openFamily && grid.querySelector('[aria-expanded="true"]');
      const id = back && back.dataset.menuId;
      openFamily = null; refresh();
      const card = id && grid.querySelector('[data-menu-id="' + id + '"]'); // 다시 그린 카드
      if (card) card.focus(); // 닫으면 연 카드로 포커스를 돌려준다
    }
    panel.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeFamily(); });
    const summary = el('div', { class: 'selected-summary', 'aria-live': 'polite' });
    const submit = button('', () => {
      const menus = draft.suggest.map((id) => ({ menuId: id })).concat(draft.custom);
      submitBallot(v, { menus });
    }, 'primary block');
    let openFamily = null;

    const visibleTabs = () => {
      const extra = Object.keys(EXTRA_TABS).filter((k) => tabMenus(v, k).length
        || (k === 'ADDED' && draft.custom.length));
      // 내가 추가한 메뉴는 맨 앞, 방장·모임 메뉴는 뒤 (UX U05)
      return extra.filter((k) => k === 'ADDED').concat(GRID_TABS, extra.filter((k) => k !== 'ADDED'));
    };

    function dismissPast(id) {
      dismissed.add(id);
      try { sessionStorage.setItem('past-dismissed-' + code, JSON.stringify([...dismissed])); } catch (e) { /* this page still works */ }
    }

    /** 펼치기 계열에서 이미 고른 후보 (계열마다 하나). */
    const pickedInFamily = (family) => draft.suggest.find((id) => {
      const x = menuById(id);
      return x && x.family === family && x.expandOrder != null;
    });

    /**
     * 메뉴 하나 고르기. 같은 펼치기 계열의 다른 후보를 이미 골랐으면 그 자리를 바꾼다(칸 수 그대로).
     * 다른 메뉴는 자동으로 빼지 않는다: 3개가 차 있으면 안내만 (명세 §6.5, §7).
     */
    function pick(m) {
      if (draft.suggest.includes(m.id)) return true;
      const sibling = m.expandOrder != null ? pickedInFamily(m.family) : null;
      if (sibling) draft.suggest[draft.suggest.indexOf(sibling)] = m.id;
      else if (total() >= 3) { setStatus(t('suggest.max')); return false; }
      else draft.suggest.push(m.id);
      setStatus('');
      return true;
    }

    function unpick(id) {
      draft.suggest = draft.suggest.filter((x) => x !== id);
      refresh();
    }

    function card(m, onclick, extraClass) {
      const options = expandOptions(v, m);
      const picked = options.length ? pickedInFamily(m.family) : (draft.suggest.includes(m.id) ? m.id : null);
      const past = v.pastExcludedIds.includes(m.id) && !dismissed.has(m.id) && !draft.suggest.includes(m.id);
      const pickedOther = picked && picked !== m.id ? menuById(picked) : null;
      return el('button', {
        type: 'button', class: 'menu-card' + (past ? ' past-excluded' : '') + (extraClass ? ' ' + extraClass : ''),
        'data-menu-id': m.id, 'aria-pressed': String(!!picked),
        'aria-expanded': options.length ? String(openFamily === m.family) : null, onclick,
      }, menuPhoto(m), el('span', { class: 'menu-name', text: menuName(m) }),
        pickedOther ? el('small', { class: 'picked-as', text: t('expand.pickedAs', { name: menuName(pickedOther) }) }) : null,
        options.length ? el('small', { class: 'expand-cue', text: t('expand.cue', { n: options.length }) }) : null,
        past ? el('small', { class: 'past-label', text: t('pastExcluded') }) : null);
    }

    function onCard(m) {
      if (v.pastExcludedIds.includes(m.id) && !dismissed.has(m.id) && !draft.suggest.includes(m.id)) {
        dismissPast(m.id); refresh(); return;
      }
      if (expandOptions(v, m).length) {
        // 아직 안 고른 계열: 카드의 실제 메뉴를 고르면서 펼친다(빈 칸 필요). 고른 계열: 선택 그대로 다시 연다.
        if (!pickedInFamily(m.family) && !pick(m)) return;
        openFamily = m.family;
      } else if (draft.suggest.includes(m.id)) {
        draft.suggest = draft.suggest.filter((x) => x !== m.id);
      } else {
        pick(m);
      }
      refresh();
    }

    /** 펼치기 창은 그 카드가 있는 줄 바로 아래에 끼워 넣는다 (3열 기준, 좁은 화면에서도 카드와 가깝게). */
    function renderPanel() {
      const cardMenu = openFamily && v.menus.find((x) => x.family === openFamily && x.slot != null);
      if (!cardMenu || draft.category !== cardMenu.displayCategory) {
        panel.hidden = true; scrim.hidden = true; panel.remove(); scrim.remove(); sheetFor = null; return;
      }
      const cards = [...grid.children];
      const index = cards.findIndex((c) => c.dataset.menuId === cardMenu.id);
      const rowEnd = Math.min(cards.length, Math.floor(index / 3) * 3 + 3) - 1;
      cards[rowEnd].after(scrim, panel);
      const options = expandOptions(v, cardMenu);
      const list = el('div', { class: 'menu-grid options' });
      for (const o of options) {
        list.append(el('button', {
          type: 'button', class: 'menu-card option', 'data-menu-id': o.id, 'aria-pressed': String(draft.suggest.includes(o.id)),
          onclick: () => { if (pick(o)) refresh(); },
        }, menuPhoto(o), el('span', { class: 'menu-name', text: menuName(o) })));
      }
      panel.replaceChildren(el('span', { class: 'grabber', 'aria-hidden': 'true' }),
        el('h3', { text: t('expand.title') }),
        el('p', { class: 'muted small', text: t('expand.hint') }), list,
        button(t('expand.close'), closeFamily, 'block'));
      panel.hidden = false; scrim.hidden = false;
      if (sheetFor !== openFamily) { sheetFor = openFamily; panel.querySelector('button').focus({ preventScroll: true }); }
    }

    function renderTabs() {
      tabs.replaceChildren(...visibleTabs().map((k) => el('button', {
        type: 'button', class: 'chip', role: 'tab', 'aria-selected': String(draft.category === k),
        'aria-pressed': String(draft.category === k), text: t('tab.' + k),
        onclick: () => { draft.category = k; refresh(); },
      })));
    }

    function renderGrid() {
      const list = tabMenus(v, draft.category);
      const cards = list.map((m) => card(m, () => onCard(m)));
      if (draft.category === 'ADDED') {
        for (const c of draft.custom) {
          cards.push(el('div', { class: 'menu-card static', 'aria-pressed': 'true' },
            FoodArt.decorate(el('span', { class: 'menu-photo' }), c.customName), el('span', { class: 'menu-name', text: c.customName }),
            el('small', { class: 'muted', text: t('add.customLabel') })));
        }
      }
      grid.replaceChildren(...cards);
      if (!cards.length) grid.append(el('p', { class: 'muted', text: t('suggest.emptyTab') }));
    }

    function renderSummary() {
      summary.replaceChildren(el('strong', { text: t('suggest.selected', { n: total() }) }));
      for (const id of draft.suggest) {
        const m = menuById(id);
        if (!m) continue;
        // 칩 이름: 위치로 이동·강조(해제 아님), ×: 해제만 (UX U06)
        summary.append(el('span', { class: 'pick-chip' },
          el('button', { type: 'button', class: 'link', text: menuName(m), onclick: () => reveal(m) }),
          el('button', { type: 'button', class: 'remove', text: '×', 'aria-label': t('suggest.remove', { name: menuName(m) }),
            onclick: () => unpick(id) })));
      }
      draft.custom.forEach((choice) => {
        summary.append(el('span', { class: 'pick-chip' },
          el('button', { type: 'button', class: 'link', text: choice.customName,
            onclick: () => { draft.category = 'ADDED'; refresh(); } }),
          el('button', { type: 'button', class: 'remove', text: '×', 'aria-label': t('suggest.remove', { name: choice.customName }),
            onclick: () => { draft.custom = draft.custom.filter((x) => x !== choice); refresh(); } })));
      });
      submit.textContent = total() ? t('suggest.submit', { n: total() }) : t('suggest.none');
    }

    /** 메뉴 위치로 이동·스크롤·잠시 강조. 펼치기 후보면 그 계열 창을 연다. */
    function reveal(m) {
      if (m.origin === 'RECENT' && recent) {
        refresh();
        const target = recent.querySelector('[data-menu-id="' + m.id + '"]');
        if (target) { target.scrollIntoView({ block: 'center' }); target.classList.add('flash'); setTimeout(() => target.classList.remove('flash'), 1200); }
        return;
      }
      const home = homeOf(v, m);
      draft.category = home.tab;
      if (expandOptions(v, home.card).length) openFamily = home.card.family;
      refresh();
      const target = (m.expandOrder != null && openFamily ? panel : grid).querySelector('[data-menu-id="' + m.id + '"]')
        || grid.querySelector('[data-menu-id="' + home.card.id + '"]');
      if (target) {
        target.scrollIntoView({ block: 'center', behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
        target.classList.add('flash');
        setTimeout(() => target.classList.remove('flash'), 1200);
        target.focus({ preventScroll: true });
      }
    }

    // 모임 방: 지난번 선택했던 메뉴 최대 3개 (명세 §8, U05). 자동 선택 없음, 실제 기록 메뉴 그대로.
    const recentMenus = v.menus.filter((m) => m.origin === 'RECENT');
    const recent = recentMenus.length ? el('section', { class: 'recent-strip', 'aria-label': t('recent.title') },
      el('h3', { text: t('recent.title') }), el('div', { class: 'menu-grid three' })) : null;
    function renderRecent() {
      if (recent) recent.lastChild.replaceChildren(...recentMenus.map((m) => card(m, () => onCard(m))));
    }

    function refresh() {
      renderTabs(); renderGrid(); renderPanel(); renderSummary(); renderRecent();
    }

    // 배치: 안내 → 검색 → 탭 → 카드 (UX U05)
    stage.append(addMenuBox((choice) => {
      if (choice.menuId) {
        const m = menuById(choice.menuId);
        if (!m) return;
        if (v.pastExcludedIds.includes(m.id) && !dismissed.has(m.id)) dismissPast(m.id);
        // 방에 있는 메뉴(그리드 카드·펼치기 후보·CSV·모임)는 그 위치에서 고르고 보여 준다
        if (pick(m)) reveal(m);
        return;
      }
      if (draft.custom.some((c) => c.customName === choice.customName)) return;
      if (total() >= 3) { setStatus(t('suggest.max')); return; }
      draft.custom.push(choice);
      draft.category = 'ADDED';
      refresh();
    }), ...(recent ? [recent] : []), tabs, grid);
    stage.append(el('p', { class: 'muted small', text: t('lockedHint') }));
    refresh();
    // 선택 칩과 확정 버튼은 스크롤과 상관없이 하단 고정 영역에 (UX U02, U05)
    setActions(summary, submit);
  }

  /** '다른 메뉴 추가': 카탈로그·별칭 검색 → 없으면 분류를 골라 직접 추가 */
  function addMenuBox(onPick) {
    const input = el('input', { type: 'search', maxlength: '60', placeholder: t('add.placeholder'), 'aria-label': t('add.placeholder') });
    const results = el('ul', { class: 'list results', 'aria-live': 'polite' });
    const category = el('select', { 'aria-label': t('add.category') },
      ...['KOREAN', 'CHINESE', 'JAPANESE', 'WESTERN', 'OTHER'].map((c) => el('option', { value: c, text: t('cat.' + c) })));
    let timer = null;
    let seq = 0;

    async function search(mySeq) {
      const q = input.value.trim();
      results.replaceChildren();
      if (!q) return;
      try {
        const { data } = await Api.get(R + '/catalog?q=' + encodeURIComponent(q));
        if (mySeq !== seq) return;
        for (const item of data.items.slice(0, 6)) {
          const label = (EN && item.nameEn) ? item.nameEn : item.name;
          results.append(el('li', null, button(label + ' · ' + t('cat.' + item.category), () => {
            onPick(item.inRoom ? { menuId: item.roomMenuId, label } : { customName: item.name, category: item.category });
            input.value = ''; seq++; results.replaceChildren();
          }, 'link')));
        }
        if (!data.exactMatch) {
          results.append(el('li', { class: 'muted small', text: t('add.noResult') }),
            el('li', { class: 'row' }, category, button(t('add.custom', { name: q }), () => {
              onPick({ customName: q, category: category.value });
              input.value = ''; seq++; results.replaceChildren();
            }, 'small')));
        }
      } catch (e) { if (mySeq === seq) handleError(e); }
    }
    input.addEventListener('input', () => {
      clearTimeout(timer);
      const mySeq = ++seq;
      results.replaceChildren();
      timer = setTimeout(() => search(mySeq), 250);
    });
    return el('details', { class: 'card', open: true }, el('summary', { text: t('add.title') }), input, results);
  }

  // ------------------------------------------------------------ 1차 빈 제안

  function stageNoSuggest(stage, v) {
    stage.append(el('p', { text: t('noSuggest.lead') }));
    if (v.self.host) {
      setActions(button(t('noSuggest.retry'), () => act(() => Api.post(R + '/suggestion-retries')), 'primary block'),
        button(t('noSuggest.end'), () => act(() => Api.post(R + '/end')), 'block'));
    } else {
      stage.append(el('p', { class: 'muted', text: t('noSuggest.wait') }));
      setActions();
    }
  }

  // ------------------------------------------------------------ 2차 일반 불호 → 절대 제외 (명세 §9.1, U07)
  // 화면1에서 별로인 메뉴 D를 모두 고르고, 화면2에서 그중 꼭 뺄 메뉴 X를 고른다. X ⊆ D ⊆ 후보.
  // 두 화면 사이에 다른 사람을 기다리지 않고, 마지막에 한 번만 제출한다.
  // 서버 표는 메뉴마다 의견 하나: X는 CANNOT_EAT, D−X는 PREFERENCE.

  function stageVeto(stage, v) {
    if (v.self.submitted && !editing) {
      const mine = (v.myBallot && v.myBallot.vetoes) || [];
      const of = (reason) => mine.filter((x) => x.reason === reason).map((x) => x.menuId);
      const dislikes = of('PREFERENCE'), excludes = of('CANNOT_EAT');
      if (!mine.length) stage.append(el('p', { text: t('dislike.mineNone') }));
      if (dislikes.length) stage.append(el('p', { text: t('dislike.mineDislike', { list: names(dislikes) }) }));
      if (excludes.length) stage.append(el('p', { text: t('dislike.mineExclude', { list: names(excludes) }) }));
      stage.append(el('p', { class: 'muted', text: t('submittedWait') }));
      setActions(button(t('editBallot'), () => {
        draft.dislikes = mine.map((x) => x.menuId);
        draft.excludes = excludes;
        draft.vetoStep = 'DISLIKE';
        editing = true; stageKey = null; render(view);
      }, 'primary block'));
      return;
    }
    // 후보 순서를 따르고, 후보가 아닌 값은 버린다 (재접속·후보 변경 대비)
    draft.dislikes = v.candidateIds.filter((id) => draft.dislikes.includes(id) && !v.mySuggestions.includes(id));
    draft.excludes = draft.dislikes.filter((id) => draft.excludes.includes(id));
    if (draft.vetoStep === 'EXCLUDE' && draft.dislikes.length) vetoExcludeStep(stage, v);
    else vetoDislikeStep(stage, v);
  }

  function rerenderStage() { stageKey = null; render(view); window.scrollTo(0, 0); }

  function opinionCard(m, pressed, label, onclick) {
    return el('button', {
      type: 'button', class: 'menu-card' + (pressed ? ' ' + label.cls : ''), 'data-menu-id': m.id,
      'aria-pressed': String(pressed), onclick,
    }, menuPhoto(m), el('span', { class: 'menu-name', text: menuName(m) }),
      el('small', { class: 'opinion-tag', text: pressed ? label.text : '' }));
  }

  function vetoDislikeStep(stage, v) {
    draft.vetoStep = 'DISLIKE';
    stage.append(el('p', { class: 'step-label', text: t('dislike.step', { n: 1 }) }),
      el('h2', { text: t('dislike.title') }), el('p', { class: 'muted', text: t('dislike.lead') }));
    const grid = el('div', { class: 'menu-grid opinion-grid' });
    const label = { cls: 'disliked', text: t('dislike.tag') };
    for (const id of v.candidateIds) {
      const m = menuById(id);
      if (v.mySuggestions.includes(id)) {
        grid.append(el('div', { class: 'menu-card static own', 'aria-disabled': 'true' }, menuPhoto(m),
          el('span', { class: 'menu-name', text: menuName(m) }), el('small', { class: 'opinion-tag own', text: t('dislike.own') })));
        continue;
      }
      const card = opinionCard(m, draft.dislikes.includes(id), label, () => {
        if (draft.dislikes.includes(id)) {
          draft.dislikes = draft.dislikes.filter((x) => x !== id);
          draft.excludes = draft.excludes.filter((x) => x !== id); // X ⊆ D 유지
        } else {
          draft.dislikes.push(id);
        }
        const on = draft.dislikes.includes(id);
        card.className = 'menu-card' + (on ? ' disliked' : '');
        card.setAttribute('aria-pressed', String(on));
        card.querySelector('.opinion-tag').textContent = on ? label.text : '';
        refresh();
      });
      grid.append(card);
    }
    stage.append(grid, el('p', { class: 'notice-box', text: t('veto.disclosure') }));

    const next = button('', () => {
      if (!draft.dislikes.length) { submitVetoes(v); return; } // 불호가 없으면 둘째 화면 생략
      draft.vetoStep = 'EXCLUDE'; rerenderStage();
    }, 'primary block');
    function refresh() {
      const n = draft.dislikes.length;
      next.textContent = n ? t('dislike.next', { n }) : t('dislike.none');
    }
    refresh();
    setActions(next);
  }

  function vetoExcludeStep(stage, v) {
    stage.append(el('p', { class: 'step-label', text: t('dislike.step', { n: 2 }) }),
      el('h2', { text: t('exclude.title') }), el('p', { class: 'muted', text: t('exclude.lead') }),
      el('p', { class: 'notice-box', text: t('exclude.warn') }));
    const grid = el('div', { class: 'menu-grid opinion-grid' });
    const label = { cls: 'excluded', text: t('exclude.tag') };
    for (const id of draft.dislikes) {
      const m = menuById(id);
      const card = opinionCard(m, draft.excludes.includes(id), label, () => {
        if (draft.excludes.includes(id)) draft.excludes = draft.excludes.filter((x) => x !== id);
        else draft.excludes.push(id);
        const on = draft.excludes.includes(id);
        card.className = 'menu-card' + (on ? ' excluded' : '');
        card.setAttribute('aria-pressed', String(on));
        card.querySelector('.opinion-tag').textContent = on ? label.text : '';
        refresh();
      });
      grid.append(card);
    }
    stage.append(grid);

    const back = button(t('exclude.back'), () => { draft.vetoStep = 'DISLIKE'; rerenderStage(); }, 'block');
    const done = button('', () => submitVetoes(v), 'primary block');
    function refresh() {
      const n = draft.excludes.length;
      done.textContent = n ? t('exclude.done', { n }) : t('exclude.doneNone');
    }
    refresh();
    setActions(done, back);
  }

  function submitVetoes(v) {
    const vetoes = draft.dislikes.map((menuId) =>
      ({ menuId, reason: draft.excludes.includes(menuId) ? 'CANNOT_EAT' : 'PREFERENCE' }));
    draft.vetoStep = 'DISLIKE';
    submitBallot(v, { vetoes });
  }

  function submitBallot(v, data) {
    act(async () => {
      const response = await Api.post(R + '/phases/' + v.phaseId + '/ballots', data);
      editing = false;
      stageKey = null;
      return response;
    });
  }

  // ------------------------------------------------------------ 3차 방법 선택·다수결

  // ------------------------------------------------------------ 계열 동점: 방식 투표 → 결선 (명세 §9.3)
  // 방장이 아니라 참가자 전원이 고른다. 각각 30초 또는 전원 제출 즉시 마감.

  /** 공동 최고 계열. 유효 세부 메뉴가 여럿이면 계열명, 하나면 메뉴명 (서버가 정한 이름). */
  function tiedFamily(v, id) { return (v.tiedFamilies || []).find((f) => f.id === id); }
  function familyLabel(v, id) {
    const f = tiedFamily(v, id);
    return f ? ((EN && f.nameEn) ? f.nameEn : f.name) : names([id]);
  }
  function familyCard(v, id, attrs) {
    const f = tiedFamily(v, id);
    const kinds = f && f.menuIds.length > 1 ? el('small', { class: 'expand-cue', text: t('tie.kinds', { list: names(f.menuIds) }) }) : null;
    const tag = attrs && attrs.onclick ? 'button' : 'div';
    return el(tag, Object.assign({ class: 'menu-card' + (tag === 'div' ? ' static' : ''), 'data-menu-id': id },
      tag === 'button' ? { type: 'button' } : {}, attrs || {}),
    menuPhoto(menuById(id)), el('span', { class: 'menu-name', text: familyLabel(v, id) }), kinds);
  }
  function tiedGrid(v, attrs) {
    const grid = el('div', { class: 'menu-grid' });
    for (const id of v.candidateIds) grid.append(familyCard(v, id, attrs && attrs(id)));
    return grid;
  }

  function stageChoose(stage, v) {
    stage.append(el('h2', { text: t('tie.title', { n: v.candidateIds.length }) }),
      el('p', { class: 'muted', text: t('tie.lead') }), tiedGrid(v));
    if (v.phaseDueAt) stage.append(deadlineEl(v.phaseDueAt));
    const mine = v.myBallot && v.myBallot.method;
    const options = el('div', { class: 'method-options', role: 'group', 'aria-label': t('tie.methodLabel') });
    for (const m of ['REVOTE', 'RANDOM', 'END']) {
      options.append(el('button', {
        type: 'button', class: 'method-option', 'aria-pressed': String(mine === m),
        onclick: () => { if (mine !== m) submitBallot(v, { method: m }); },
      }, el('strong', { text: t('tie.method.' + m) }), el('small', { text: t('tie.methodHint.' + m) })));
    }
    stage.append(options, el('p', { class: 'muted small', text: mine ? t('tie.voted') : t('tie.rule') }));
    setActions();
  }

  function stageMajority(stage, v) {
    if (v.self.submitted && !editing) {
      stage.append(el('h2', { text: t('runoff.title') }),
        el('p', { text: t('majority.mine', { name: familyLabel(v, v.myBallot.menuId) }) }),
        el('p', { class: 'muted', text: t('submittedWait') }));
      if (v.phaseDueAt) stage.append(deadlineEl(v.phaseDueAt));
      setActions(button(t('editBallot'), () => {
        draft.majority = v.myBallot.menuId; editing = true; stageKey = null; render(view);
      }, 'primary block'));
      return;
    }
    stage.append(el('h2', { text: t('runoff.title') }), el('p', { class: 'muted', text: t('majority.lead') }));
    if (v.phaseDueAt) stage.append(deadlineEl(v.phaseDueAt));
    const cards = new Map();
    const grid = tiedGrid(v, (id) => ({
      'aria-pressed': String(draft.majority === id),
      onclick: () => {
        draft.majority = id;
        cards.forEach((c, cid) => c.setAttribute('aria-pressed', String(cid === id)));
        submit.disabled = false;
      },
    }));
    grid.querySelectorAll('[data-menu-id]').forEach((c) => cards.set(c.dataset.menuId, c));
    stage.append(grid);
    const submit = button(t('majority.submit'), () => submitBallot(v, { menuId: draft.majority }), 'primary block');
    submit.disabled = !draft.majority;
    setActions(submit);
  }

  // ------------------------------------------------------------ 최초 실패 → 재추천 투표 → 이유 → 추천 (명세 §9.4, §10)

  /** 실패 화면: 실제 탈락 후보와 제안·일반 불호·절대 제외 인원, 재추천 여부 전원 투표 (30초). 이름·이유는 비공개. */
  function stageFailed(stage, v) {
    stage.append(el('h2', { text: t('fail.title') }));
    const list = el('div', { class: 'menu-grid fail-list' });
    stage.append(list);
    Api.get(R + '/result').then(({ data: r }) => {
      const proposed = {};
      ((r.suggest && r.suggest.candidates) || []).forEach((c) => { proposed[c.id] = c.count; });
      const excluded = {};
      ((r.veto && r.veto.excluded) || []).forEach((x) => { excluded[x.id] = x.reasons; });
      for (const id of v.candidateIds) {
        const m = menuById(id);
        if (!m) continue;
        const reasons = excluded[id] || {};
        const count = (k) => (reasons[k] ? reasons[k].count : 0);
        list.append(el('div', { class: 'menu-card static' }, menuPhoto(m), el('span', { class: 'menu-name', text: menuName(m) }),
          el('small', { class: 'muted', text: t('fail.counts', { p: proposed[id] || 0, d: count('PREFERENCE'), x: count('CANNOT_EAT') }) })));
      }
    }).catch(() => {});
    stage.append(el('p', { class: 'lead', text: t('fail.ask') }));
    if (v.phaseDueAt) stage.append(deadlineEl(v.phaseDueAt));
    const mine = v.myBallot && v.myBallot.method;
    const options = el('div', { class: 'method-options two', role: 'group', 'aria-label': t('fail.ask') });
    for (const m of ['RETRY', 'END']) {
      options.append(el('button', {
        type: 'button', class: 'method-option', 'aria-pressed': String(mine === m),
        onclick: () => { if (mine !== m) submitBallot(v, { method: m }); },
      }, el('strong', { text: t('fail.method.' + m) })));
    }
    stage.append(options, el('p', { class: 'muted small', text: mine ? t('tie.voted') : t('fail.rule') }));
    setActions();
  }

  /**
   * 이유 화면 (U09): 배정된 질문만 한 화면에 하나씩. 분절 진행 표시, 의견 종류, 사진, 큰 음식명, 회색 안내,
   * 사각 체크박스. 절대 제외의 CHECK 이유는 부모를 고르면 추가 체크가 나타난다(기본 미선택). 선택 후 재정렬 없음.
   */
  function stageReasons(stage, v) {
    const qs = v.reasonQuestions || [];
    if (v.self.submitted && !editing) {
      stage.append(el('h2', { text: t('reason.doneTitle') }), el('p', { class: 'muted', text: t('submittedWait') }));
      setActions(qs.length ? button(t('editBallot'), () => { editing = true; stageKey = null; render(view); }, 'primary block') : null);
      return;
    }
    if (!qs.length) {
      stage.append(el('p', { class: 'muted', text: t('reason.none') }));
      setActions();
      return;
    }
    if (!draft.reasons) {
      draft.reasons = {};
      draft.strict = {};
      draft.reasonStep = 0;
      for (const a of ((v.myBallot && v.myBallot.answers) || [])) {
        draft.reasons[a.menuId] = [...a.reasons];
        draft.strict[a.menuId] = [...a.strict];
      }
    }
    const step = Math.min(draft.reasonStep, qs.length - 1);
    const q = qs[step];
    const picked = draft.reasons[q.menuId] || (draft.reasons[q.menuId] = []);
    const strict = draft.strict[q.menuId] || (draft.strict[q.menuId] = []);

    const bar = el('div', { class: 'segments', role: 'progressbar', 'aria-valuemin': '1', 'aria-valuemax': String(qs.length),
      'aria-valuenow': String(step + 1), 'aria-label': t('reason.progress', { n: step + 1, total: qs.length }) });
    qs.forEach((_, i) => bar.append(el('span', { class: i <= step ? 'on' : '' })));
    const m = menuById(q.menuId) || q;
    stage.append(bar, el('p', { class: 'opinion-kind' }, el('span', { class: 'opinion-tag ' + q.opinion.toLowerCase(), text: t('reason.kind.' + q.opinion) })),
      menuPhoto(m), el('h2', { class: 'reason-menu', text: menuName(q) }),
      el('p', { class: 'muted small', text: t('reason.lead') }));

    const list = el('div', { class: 'reason-list', role: 'group', 'aria-label': menuName(q) });
    const next = button('', () => {
      if (step < qs.length - 1) { draft.reasonStep = step + 1; rerenderStage(); return; }
      const answers = qs.map((x) => ({ menuId: x.menuId, reasons: draft.reasons[x.menuId] || [], strict: draft.strict[x.menuId] || [] }))
        .filter((a) => a.reasons.length);
      draft.reasons = null;
      submitBallot(v, { answers });
    }, 'primary block');
    const updateNext = () => {
      const last = step === qs.length - 1;
      next.textContent = picked.length ? t(last ? 'reason.submitN' : 'reason.nextN', { n: picked.length }) : t(last ? 'reason.skipSubmit' : 'reason.skip');
    };
    for (const o of q.options) {
      const label = (EN && o.labelEn) ? o.labelEn : o.label;
      const box = el('input', { type: 'checkbox', checked: picked.includes(o.reasonId) });
      const row = el('label', { class: 'check-row' }, box, el('span', { text: label }));
      const item = el('div', { class: 'reason-item' }, row);
      let sub = null;
      if (o.strictLabel) {
        const subBox = el('input', { type: 'checkbox', checked: strict.includes(o.reasonId) });
        sub = el('label', { class: 'check-row sub' }, subBox, el('span', { text: (EN && o.strictLabelEn) ? o.strictLabelEn : o.strictLabel }));
        sub.hidden = !picked.includes(o.reasonId);
        subBox.addEventListener('change', () => {
          const i = strict.indexOf(o.reasonId);
          if (subBox.checked && i < 0) strict.push(o.reasonId);
          if (!subBox.checked && i >= 0) strict.splice(i, 1);
        });
        item.append(sub);
      }
      box.addEventListener('change', () => {
        const i = picked.indexOf(o.reasonId);
        if (box.checked && i < 0) picked.push(o.reasonId);
        if (!box.checked && i >= 0) {
          picked.splice(i, 1);
          const j = strict.indexOf(o.reasonId);   // 부모를 풀면 그 추가 체크도 풀린다
          if (j >= 0) strict.splice(j, 1);
          if (sub) sub.querySelector('input').checked = false;
        }
        if (sub) sub.hidden = !box.checked;
        updateNext();
      });
      list.append(item);
    }
    stage.append(list);
    updateNext();
    const prev = step > 0 ? button(t('reason.prev'), () => { draft.reasonStep = step - 1; rerenderStage(); }, 'block') : null;
    setActions(next, prev);
  }

  /** 그룹 제목: 한국어는 계산 시점 문구, 영어는 같은 근거로 만든 문장. */
  function groupTitle(g) {
    if (!EN) return g.title;
    const special = t('rec.title.' + g.kind + '.' + g.tag);
    return special !== 'rec.title.' + g.kind + '.' + g.tag ? special : t('rec.title.' + g.kind, { tag: g.tagNameEn || g.tag });
  }
  function groupExplanation(g) {
    if (!EN) return g.explanation;
    const special = t('rec.explain.' + g.kind + '.' + g.tag);
    return special !== 'rec.explain.' + g.kind + '.' + g.tag ? special : t('rec.explain.' + g.kind);
  }

  /** 추천 수용 (U10): 이유 문장 + 설명 + 카드 최대 3개씩. 처음엔 아무것도 고르지 않는다. 개수 제한 없음. */
  function stageRecommend(stage, v) {
    const rec = v.recommendation || { groups: [] };
    if (v.self.submitted && !editing) {
      const mine = (v.myBallot && v.myBallot.menuIds) || [];
      stage.append(el('h2', { text: t('recommend.title') }),
        el('p', { text: mine.length ? t('recommend.mine', { list: names(mine) }) : t('recommend.mineNone') }),
        el('p', { class: 'muted', text: t('submittedWait') }));
      setActions(button(t('editBallot'), () => {
        draft.suggest = [...mine]; editing = true; stageKey = null; render(view);
      }, 'primary block'));
      return;
    }
    const all = rec.groups.flatMap((g) => g.cards.map((c) => c.menuId));
    const cards = new Map();
    const submit = button('', () => submitBallot(v, { recommendationIds: draft.suggest }), 'primary block');
    const allBox = el('input', { type: 'checkbox' });
    const update = () => {
      cards.forEach((c, id) => c.setAttribute('aria-pressed', String(draft.suggest.includes(id))));
      allBox.checked = all.length > 0 && all.every((id) => draft.suggest.includes(id));
      submit.textContent = t('recommend.submit', { n: draft.suggest.length });
      submit.disabled = !draft.suggest.length;
    };
    allBox.addEventListener('change', () => { draft.suggest = allBox.checked ? [...all] : []; update(); });
    stage.append(el('h2', { text: t('recommend.title') }), el('p', { text: t('recommend.lead') }),
      el('div', { class: 'rec-head' }, el('p', { class: 'muted', text: t('recommend.pick') }),
        el('label', { class: 'check-row' }, allBox, el('span', { text: t('recommend.all') }))));
    for (const g of rec.groups) {
      const grid = el('div', { class: 'menu-grid three' });
      for (const c of g.cards) {
        const m = menuById(c.menuId);
        if (!m) continue;
        const unconfirmed = (EN ? c.unconfirmedEn : c.unconfirmed) || [];
        const card = el('button', { type: 'button', class: 'menu-card', 'aria-pressed': 'false', 'data-menu-id': c.menuId,
          onclick: () => {
            const i = draft.suggest.indexOf(c.menuId);
            if (i >= 0) draft.suggest.splice(i, 1); else draft.suggest.push(c.menuId);
            update();
          } }, menuPhoto(m), el('strong', { text: menuName(m) }),
        unconfirmed.length ? el('small', { class: 'confirm-note', text: t('recommend.confirm', { list: unconfirmed.join(', ') }) }) : null);
        cards.set(c.menuId, card);
        grid.append(card);
      }
      stage.append(el('section', { class: 'rec-group' }, el('h3', { text: groupTitle(g) }),
        el('p', { class: 'muted small', text: groupExplanation(g) }), grid));
    }
    stage.append(el('p', { class: 'notice-box small', text: t('recommend.caution') }));
    update();
    setActions(submit, button(t('recommend.none'), () => { draft.suggest = []; submitBallot(v, { recommendationIds: [] }); }, 'block'));
  }

  // ------------------------------------------------------------ 3차 게임

  const label = (id) => familyLabel(view, id); // 계열 동점 룰렛이면 계열 이름
  const counterEl = () => el('p', { id: 'game-counter', class: 'muted', 'aria-live': 'polite' });
  const deadlineEl = (iso) => el('p', { class: 'deadline', 'data-deadline': iso });

  function stageSupport(stage, v) {
    const g = v.game;
    stage.append(el('p', { text: t('support.lead') }), el('p', { class: 'muted small', text: t('support.rule') }),
      deadlineEl(g.supportDeadline), counterEl());
    if (g.mySupport) {
      stage.append(el('p', { class: 'big', text: t('support.mine', { name: label(g.mySupport) }) }),
        el('p', { class: 'muted', text: t('submittedWait') }));
    } else {
      const grid = el('div', { class: 'menu-grid' });
      for (const id of v.candidateIds) {
        grid.append(el('button', { type: 'button', class: 'menu-card', text: label(id),
          onclick: () => act(() => Api.post(R + '/game/support', { menuId: id })) }));
      }
      stage.append(grid, el('p', { class: 'muted small', text: t('support.locked') }));
    }
    setActions();
  }

  function gameTitle(g) {
    return el('p', { class: 'state-badge game', text: t('gameType', { type: t('game.' + g.type) }) });
  }

  function stageLadderPick(stage, v) {
    const g = v.game;
    const box = el('div', { class: 'ladder-box' });
    stage.append(gameTitle(g), el('p', { text: v.self.host ? t('ladder.pickLead') : t('ladder.wait') }),
      deadlineEl(v.phaseDueAt), box);
    Core.ladder(box, { slots: g.ladder.slots,
      onPick: v.self.host ? (n) => act(() => Api.post(R + '/game/ladder-pick', { slot: n })) : null });
    setActions();
  }

  function stageSkillReady(stage, v) {
    const g = v.game;
    stage.append(gameTitle(g), el('p', { text: t('five.lead') }), counterEl());
    if (!g.mySupport) stage.append(el('p', { class: 'muted', text: t('five.watch') }));
    const buttons = [];
    if (g.mySupport) {
      const ready = button(g.myReady ? t('five.readyDone') : t('five.ready'), () => act(() => Api.post(R + '/game/ready')), 'primary block');
      ready.disabled = g.myReady;
      buttons.push(ready);
    }
    if (v.self.host) {
      if (g.readyCount > 0) {
        buttons.push(button(t('five.startReady'), () => act(() => Api.post(R + '/game/start-ready')), 'block'));
      } else {
        buttons.push(button(t('five.fallback'), () => act(() => Api.post(R + '/game/fallback')), 'block'));
      }
    }
    setActions(...buttons);
  }

  /**
   * 5초 맞추기: 서버 serverTime과 왕복 시간으로 시작 예정 시각을 이 기기의 performance.now()에 매핑하고,
   * 시작 후 숫자를 숨긴 채 Stop까지의 경과를 이 기기의 단조 시계로 잰다.
   * 정지 요청의 네트워크 시간은 기록에 더하지 않는다. 시작이 지난 뒤 처음 열린 화면은 관전.
   */
  function stageSkillPlay(stage, v) {
    const g = v.game;
    if (!five || five.startAt !== g.startAt) {
      const startPerf = sync.receivedAt + (Date.parse(g.startAt) - sync.serverMs) - sync.rtt / 2;
      five = { startAt: g.startAt, startPerf, spectator: !g.canPlay || performance.now() >= startPerf,
        elapsed: null, raf: null, sent: false };
    }
    stage.append(gameTitle(g), counterEl());
    const big = el('p', { class: 'five-display', 'aria-live': 'assertive' });
    const note = el('p', { class: 'muted' });
    stage.append(big, note);

    if (g.hasRecord || five.sent) {
      big.textContent = five.elapsed != null ? (five.elapsed / 1000).toFixed(2) + 's' : '✓';
      note.textContent = five.elapsed != null
        ? t('five.myRecord', { sec: (five.elapsed / 1000).toFixed(2), err: Core.errorMs(five.elapsed) }) : t('submittedWait');
      setActions();
      return;
    }
    if (five.spectator) {
      big.textContent = '👀';
      note.textContent = g.mySupport && g.canPlay ? t('five.spectate') : t('five.watch');
      setActions();
      return;
    }

    const stop = button(t('five.stop'), () => {
      const elapsed = Math.round(performance.now() - five.startPerf);
      if (elapsed < 0 || five.sent) return;
      five.elapsed = Math.min(elapsed, 10000);
      five.sent = true;
      cancelAnimationFrame(five.raf);
      act(() => Api.post(R + '/game/records', { elapsedMs: five.elapsed }));
    }, 'primary block stop');
    stop.disabled = true;
    setActions(stop);

    cancelAnimationFrame(five.raf);
    const loop = () => {
      const rem = five.startPerf - performance.now();
      if (rem > 3000) { big.textContent = ''; note.textContent = t('five.soon'); }
      else if (rem > 0) { big.textContent = String(Math.ceil(rem / 1000)); note.textContent = t('five.soon'); }
      else if (-rem <= 10000) { big.textContent = '?'; note.textContent = t('five.go'); stop.disabled = false; }
      else { big.textContent = '—'; note.textContent = t('five.noRecord'); stop.disabled = true; return; }
      five.raf = requestAnimationFrame(loop);
    };
    loop();
  }

  function fiveTable(fv) {
    if (!fv || !fv.teams || !fv.teams.length) return fv ? el('p', { class: 'muted small', text: t('five.outcome.' + fv.outcome) }) : null;
    const box = el('div', { class: 'five-table' }, el('p', { class: 'muted small', text: t('five.outcome.' + fv.outcome) }));
    for (const team of fv.teams) {
      box.append(el('p', null, el('strong', { text: team.avgErrorMs == null
        ? t('five.teamNone', { name: label(team.menuId) })
        : t('five.team', { name: label(team.menuId), avg: team.avgErrorMs, n: team.validCount }) })),
      el('p', { class: 'muted small', text: team.players.map((p) => t('five.player',
        { name: p.nickname, err: p.errorMs == null ? '—' : p.errorMs + 'ms' })).join(', ') }));
    }
    return box;
  }

  function stageReveal(stage, v) {
    const g = v.game;
    const r = g.reveal;
    const winnerName = label(r.winnerId);
    const result = el('p', { class: 'final-menu', hidden: true, text: t('reveal.winner', { name: winnerName }) });
    const remaining = Math.max(800, Math.min(4000, Date.parse(r.revealAt) - serverNow()));
    const duration = revealPlayed === r.winnerId ? 0 : remaining;
    revealPlayed = r.winnerId;
    stage.append(gameTitle(g));
    let played;
    if (r.via === 'LADDER') {
      const box = el('div', { class: 'ladder-box' });
      stage.append(el('p', { class: 'muted', text: t('ladder.started', { n: g.ladder.start + 1 }) }), box);
      played = Core.ladder(box, { slots: g.ladder.slots, levels: g.ladder.levels, rungs: g.ladder.rungs,
        bottoms: g.ladder.bottoms.map(label), start: g.ladder.start }, { durationMs: duration });
    } else if (r.wheel) {
      if (r.five) stage.append(fiveTable(r.five));
      const canvas = el('canvas', { class: 'game-canvas', 'aria-label': winnerName });
      stage.append(canvas);
      const slices = r.wheel.map((x) => ({ label: label(x.menuId), weight: x.weight }));
      const idx = r.wheel.findIndex((x) => x.menuId === r.winnerId);
      const opts = { durationMs: duration, seed: code + r.winnerId };
      played = r.via === 'PINBALL' ? Core.pinball(canvas, slices, idx, opts) : Core.roulette(canvas, slices, idx, opts);
    } else {
      stage.append(fiveTable(r.five));
      played = Promise.resolve();
    }
    stage.append(result);
    played.then(() => { result.hidden = false; });
    setActions();
  }

  // ------------------------------------------------------------ 결과

  async function stageClosed(stage, v) {
    // 결과 행동 (U11): 하단에는 '모임 저장하기'와 '홈으로'만 두어 결과 사진을 가리지 않는다.
    // 새 방·CSV는 보조 경로라 결과 아래 본문 링크로 둔다.
    const save = v.self.host && !v.groupId
      ? el('a', { class: 'btn primary', href: '/me/rooms/' + encodeURIComponent(code) + '/save', text: t('saveMeetup') }) : null;
    setActions(el('div', { class: 'dock-row' }, save,
      el('a', { class: 'btn' + (save ? ' secondary' : ' primary'), href: '/', text: t('result.home') })));
    const csvHref = root.dataset.account === 'true' ? '/api/me/rooms/' + encodeURIComponent(code) + '/result.csv'
      : v.self.host ? R + '/result.csv' : null;
    const more = el('p', { class: 'result-more' }, el('a', { href: '/rooms/new', text: t('result.newRoom') }),
      csvHref ? el('a', { href: csvHref, download: '', text: t('csv.download') }) : null);
    let r;
    try { ({ data: r } = await Api.get(R + '/result')); } catch (e) {
      handleError(e);
      stage.append(button(t('retry'), () => { stage.replaceChildren(); stageClosed(stage, v); }, 'block'));
      return;
    }
    const box = el('div');
    // 통합 결과 (RoomResults): 단독·공동 종료·전원/공동/부분 수용·미결정 (명세 §11)
    const res = r.result;
    const accepted = res && ['ALL_ACCEPTED', 'JOINT_ACCEPTED', 'PARTIAL_ACCEPTED'].includes(res.type);
    const itemName = (it) => (EN && it.nameEn) ? it.nameEn : it.name;
    // 재추천 수용 인원 / 고정 N과 얇은 비율 막대 (U11 A안 정보 구조). 무응답은 수용이 아니다.
    const share = (it) => {
      const fill = el('span');
      fill.style.width = Math.round(100 * it.accepted / Math.max(1, res.members)) + '%'; // CSP: style 속성 대신 CSSOM
      return el('div', { class: 'share' },
        el('p', { class: 'small', text: t('result.share', { n: it.accepted, total: res.members }) }),
        el('span', { class: 'share-bar', role: 'img', 'aria-label': t('result.share', { n: it.accepted, total: res.members }) }, fill));
    };
    if (res && res.type === 'ALL_ACCEPTED') {
      const it = res.items[0];
      box.append(el('div', { class: 'result-item solo' }, menuPhoto(menuById(it.menuId) || { name: it.photoName }),
        el('p', { class: 'final-menu', text: itemName(it) }),
        el('p', { class: 'all-picked' }, el('span', { class: 'check-badge', 'aria-hidden': 'true', text: '✓' }),
          document.createTextNode(t('result.allPicked', { n: res.members })))));
    } else if (accepted) {
      const two = res.items.length === 2;
      const unanimous = ((r.recommendation && r.recommendation.counts) || []).filter((c) => c.count === res.members).length;
      box.append(el('h2', { class: 'result-title', text: t(two ? 'result.twoTitle' : 'result.type.PARTIAL_ACCEPTED') }));
      if (two) {
        box.append(el('p', { class: 'muted', text: res.type === 'JOINT_ACCEPTED'
          ? t(unanimous > 2 ? 'result.jointOfMany' : 'result.joint') : t('result.partial') }));
      }
      const list = el('div', { class: 'result-items' + (two ? ' multi' : '') });
      for (const it of res.items) {
        list.append(el('div', { class: 'result-item accepted' }, menuPhoto(menuById(it.menuId) || { name: it.photoName }),
          el('p', { class: 'final-menu', text: itemName(it) }), share(it)));
      }
      box.append(list);
    } else if (res && res.items.length) {
      box.append(el('p', { class: 'muted', text: t('result.type.' + res.type) }));
      const list = el('div', { class: 'result-items' + (res.items.length > 1 ? ' multi' : '') });
      for (const it of res.items) {
        const card = el('div', { class: 'result-item' }, menuPhoto(menuById(it.menuId) || { name: it.photoName }),
          el('p', { class: 'final-menu', text: (EN && it.nameEn) ? it.nameEn : it.name }));
        if (it.family && it.menuIds.length > 1) card.append(el('p', { class: 'muted small', text: t('tie.kinds', { list: names(it.menuIds) }) }));
        if (it.accepted != null) card.append(el('p', { text: t('result.accepted', { n: it.accepted, total: res.members }) }));
        list.append(card);
      }
      box.append(list);
      if (res.method) box.append(el('p', { class: 'muted small', text: t('result.method.' + res.method) }));
    } else {
      // 미결정: 중립 식기 표시, 가짜 음식 없음 (U11)
      box.append(el('div', { class: 'undecided' }, el('span', { class: 'undecided-icon', 'aria-hidden': 'true', text: '🍽' }),
        el('h2', { text: t('result.undecided') })),
      el('p', { class: 'final-reason muted', text: t('result.reason.' + (r.closeReason || 'NO_SUGGESTIONS')) }));
    }
    if (r.closeReason === 'RECOMMENDATION_FAILED' || r.closeReason === 'ALL_VETOED') {
      box.append(el('p', { class: 'notice-box', text: t('recommend.alternative') }));
    }
    const steps = el('ol', { class: 'process' });
    const ref = (x) => (EN && x.nameEn) ? x.nameEn : x.name;
    if (r.suggest) {
      steps.append(el('li', null, el('strong', { text: t('result.suggest', { n: r.suggest.candidates.length, done: r.suggest.submitted, total: r.suggest.members }) }),
        el('p', { class: 'muted small', text: r.suggest.candidates.map((c) => ref(c) + ' ' + t('result.votes', { n: c.count })).join(', ') })));
    }
    if (r.veto) {
      steps.append(el('li', null, el('strong', { text: t('result.veto', { n: r.veto.survivors.length, done: r.veto.submitted, total: r.veto.members }) }),
        el('p', { class: 'muted small', text: r.veto.survivors.map(ref).join(', ') })));
    }
    if (r.majority) {
      steps.append(el('li', null, el('strong', { text: t('result.majority', { done: r.majority.submitted, total: r.majority.members }) }),
        el('p', { class: 'muted small', text: r.majority.counts.map((c) => ref(c) + ' ' + t('result.votes', { n: c.count })).join(', ') })));
    }
    if (r.game) {
      const gm = r.game;
      const li = el('li', null, el('strong', { text: t('result.game', { type: t('game.' + gm.type) }) }));
      if (gm.supports.length) {
        li.append(el('p', { class: 'muted small', text: t('result.supports', { list: gm.supports.map((c) => ref(c) + ' ' + c.count).join(', ') }) }));
      }
      if (gm.ladderStart) li.append(el('p', { class: 'muted small', text: t('result.ladder', { start: gm.ladderStart, n: gm.ladderSlots }) }));
      if (gm.fiveOutcome) {
        li.append(el('p', { class: 'muted small', text: t('five.outcome.' + gm.fiveOutcome) }));
        for (const team of gm.teams) {
          li.append(el('p', { class: 'muted small', text: (team.avgErrorMs == null
            ? t('five.teamNone', { name: ref(team) })
            : t('five.team', { name: ref(team), avg: team.avgErrorMs, n: team.validCount }))
            + ' — ' + team.players.map((p) => p.nickname + ' ' + (p.errorMs == null ? '—' : p.errorMs + 'ms')).join(', ') }));
        }
      }
      steps.append(li);
    }
    if (steps.children.length) box.append(el('h2', { text: t('result.process') }), steps);

    if (r.veto) {
      const details = el('details', { class: 'card' }, el('summary', { text: t('result.excluded') }));
      if (!r.veto.excluded.length) details.append(el('p', { class: 'muted', text: t('result.excludedNone') }));
      for (const x of r.veto.excluded) {
        const reasons = Object.entries(x.reasons).filter(([, g]) => g.count > 0)
          .map(([k, g]) => t('veto.' + k) + ' ' + g.count);
        if (!reasons.length) continue;
        details.append(el('p', null, el('strong', { text: ref(x) }), el('span', { class: 'muted', text: ' · ' + reasons.join(' / ') })));
      }
      box.append(details);
    }
    stage.append(box, more);
  }

  // ------------------------------------------------------------ 서버 통신

  async function refresh() {
    if (polling || busy) return; // 요청 겹침 방지
    polling = true;
    try {
      const res = await Api.get(R);
      noteSync(res);
      render(res.data);
      if (res.data.state === 'CLOSED') stopTimers();
    } catch (e) {
      handleError(e);
    } finally {
      polling = false;
    }
  }

  async function act(fn, okMessage) {
    if (busy) return;
    busy = true;
    $('actions').querySelectorAll('button').forEach((b) => { b.disabled = true; });
    try {
      const res = await fn();
      noteSync(res);
      stageKey = null;
      if (res.data) render(res.data);
      setStatus(okMessage || '');
    } catch (e) {
      handleError(e);
      stageKey = null;
    } finally {
      busy = false;
      refresh();
    }
  }

  function noteSync(res) {
    if (res && res.data && res.data.serverTime) {
      sync = { serverMs: Date.parse(res.data.serverTime), receivedAt: res.receivedAt, rtt: res.rtt };
    }
  }

  function handleError(e) {
    if (e.status === 401) { location.href = '/join/' + encodeURIComponent(code); return; }
    if (e.code === 'STATE_CHANGED' || e.code === 'PHASE_CLOSED') { setStatus(t('stale')); return; }
    if (e.code === 'ROOM_CLOSED') { setStatus(t('closed')); stopTimers(); return; }
    setStatus(e.message || t('error'));
  }

  function heartbeat() { Api.post(R + '/heartbeat').catch(() => {}); }

  function startTimers(every) {
    stopTimers();
    pollEvery = every || (view && GAME_STATES.includes(view.state) ? GAME_POLL_MS : POLL_MS);
    pollTimer = setInterval(refresh, pollEvery);
    heartbeatTimer = setInterval(heartbeat, HEARTBEAT_MS);
    clockTimer = setInterval(tickClocks, 250);
  }
  function stopTimers() { clearInterval(pollTimer); clearInterval(heartbeatTimer); clearInterval(clockTimer); pollEvery = 0; }

  // 숨김 탭에서는 멈추고, 돌아오면 즉시 동기화
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) { stopTimers(); return; }
    if (view && view.state === 'CLOSED') return;
    heartbeat(); refresh(); startTimers();
  });

  // 하단 도크 실제 높이만큼 본문 끝 여백을 둔다 (칩 줄바꿈·버튼 수·영어·safe-area에 따라 달라짐, UI-05)
  function watchDock() {
    const dock = $('actions');
    const apply = () => document.body.style.setProperty('--dock-h', dock.offsetHeight + 'px'); // CSP: CSSOM
    if (window.ResizeObserver) new ResizeObserver(apply).observe(dock);
    apply();
  }

  document.addEventListener('DOMContentLoaded', () => {
    watchDock();
    $('copy-link').textContent = t('copyLink');
    $('claim-lead').textContent = t('claimLead');
    $('claim-btn').textContent = t('claim');
    $('settings-summary').textContent = t('settings');
    $('title-label').textContent = t('titleLabel');
    $('settings-save').textContent = t('save');
    $('group-label').textContent = t('room.group');
    $('csv-title').textContent = t('csv.title');
    $('csv-hint').textContent = t('csv.hint');
    $('csv-sample').textContent = t('csv.sample');
    $('csv-file-label').textContent = t('csv.file');
    $('csv-upload').textContent = t('csv.upload');
    $('csv-form').addEventListener('submit', uploadCsv);

    $('copy-link').addEventListener('click', async () => {
      try { await navigator.clipboard.writeText(location.origin + '/join/' + code); setStatus(t('copied')); }
      catch (e) { setStatus(t('copyFailed')); }
    });
    $('claim-btn').addEventListener('click', () => act(() => Api.post(R + '/host-claims'), t('claimed')));
    $('settings-form').addEventListener('submit', (ev) => {
      ev.preventDefault();
      act(() => Api.put(R + '/settings', { title: $('title-input').value, stateVersion: view && view.stateVersion }), t('saved'));
    });

    heartbeat(); refresh(); startTimers();
  });
})();
