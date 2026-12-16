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
  /** 아이콘(공통 스프라이트). 장식이므로 읽지 않는다. */
  function icon(name, cls) {
    const NS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('class', 'icon' + (cls ? ' ' + cls : ''));
    svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS(NS, 'use');
    use.setAttribute('href', '/img/icons.svg#' + name);
    svg.append(use);
    return svg;
  }
  /** 화면 머리: 큰 제목 + 회색 안내 (시안 .h1 + .lead) */
  const stageHead = (title, lead, ...more) => el('div', { class: 'stage-head' },
    el('h1', { class: 'h1', text: title }), lead ? el('p', { class: 'lead', text: lead }) : null, ...more);
  /** 주 버튼 + 흐린 개수 (시안 '고르기 완료 2/3') */
  function setLabel(btn, text, count) {
    btn.replaceChildren(document.createTextNode(text));
    if (count != null && count !== '') btn.append(el('span', { class: 'count', text: count }));
  }
  const meterEl = (ratio, id) => {
    const fill = el('i');
    fill.style.width = Math.round(100 * Math.max(0, Math.min(1, ratio))) + '%'; // CSP: style 속성 대신 CSSOM
    return el('span', { class: 'meter', id, 'aria-hidden': 'true' }, fill);
  };
  const setStatus = (msg) => { $('status').textContent = msg || ''; };
  /** 잠깐 보이는 비차단 안내 (도크 바로 위). 같은 안내를 연달아 눌러도 하나만 보인다. */
  function toast(msg) {
    let box = $('room-toast');
    if (!box) { box = el('div', { id: 'room-toast', class: 'toast', role: 'status', 'aria-live': 'polite' }); document.body.append(box); }
    box.textContent = msg;
    box.hidden = false;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { box.hidden = true; }, 3200);
  }
  const menuName = (m) => (EN && m.nameEn) ? m.nameEn : m.name; // 사용자 입력 이름은 원문 그대로
  const menuById = (id) => view.menus.find((m) => m.id === id);
  const names = (ids) => ids.map((id) => { const m = menuById(id); return m ? menuName(m) : '?'; }).join(', ');

  // ------------------------------------------------------------ 공통 렌더링

  let revealHold = null;  // 룰렛 연출이 끝날 때까지 다음 화면(결과)을 미룬다
  let heldView = null;
  function render(v) {
    if (view && v.stateVersion < view.stateVersion) return;
    if (revealHold && v.state !== 'GAME_REVEAL') { heldView = v; return; }
    view = v;
    root.dataset.state = v.state;
    $('room-title').textContent = v.title;
    document.title = v.title;
    const count = $('member-count');
    count.lastElementChild.textContent = String(v.participantCount);
    count.setAttribute('aria-label', t('members', { n: v.participantCount }));
    $('claim-banner').hidden = !v.self.canClaimHost;

    const isLobbyHost = v.state === 'LOBBY' && v.self.host;
    $('settings-open').hidden = !isLobbyHost;
    if (!isLobbyHost) closeSettings();
    if (isLobbyHost && document.activeElement !== $('title-input')) $('title-input').value = v.title;
    if (isLobbyHost) { renderCsvList(v); loadGroups(v); }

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
    renderSteps(v);
    renderMembers(v); // 대기실·기다림 화면의 사람 목록 (있을 때만)
    // 다른 사람 제출·입장을 화면을 다시 그리지 않고 반영
    if ($('wait-left')) $('wait-left').textContent = waitLeft(v);
    if ($('wait-meter')) $('wait-meter').firstChild.style.width = Math.round(100 * v.submittedCount / Math.max(1, v.participantCount)) + '%';
    if ($('wait-count')) $('wait-count').textContent = t('progress', { done: v.submittedCount, total: v.participantCount });
    if ($('start-note')) $('start-note').textContent = startNote(v);
    if ($('people-count')) $('people-count').textContent = t('people.count', { n: v.participantCount });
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
      e.classList.toggle('urgent', left <= 10);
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
      $('csv-file').dispatchEvent(new Event('change'));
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

  const PHASE_STATES = ['SUGGEST', 'VETO', 'CHOOSE', 'MAJORITY', 'FAILED', 'REASONS', 'RECOMMEND'];

  /**
   * 방 안의 세 단계 막대와 글자 (시안 03~07): 지난 단계는 차콜, 지금 단계는 노랑.
   * 오른쪽 글자는 제출 인원. 빼기 단계에서 고르는 중이면 '1/2'·'2/2', 이유 질문은 질문 수만큼 막대.
   */
  function renderSteps(v) {
    const step = v.state === 'SUGGEST' || v.state === 'NO_SUGGESTIONS' ? 1 : v.state === 'VETO' ? 2
      : ['LOBBY', 'CLOSED'].includes(v.state) ? 0 : 3;
    const bar = $('steps');
    const q = v.state === 'REASONS' && reasonSteps;
    bar.hidden = step === 0;
    $('step-label').hidden = step === 0 || !!q;
    const n = q ? q.total : 3;
    const now = q ? q.now : step;
    if (bar.children.length !== n) bar.replaceChildren(...Array.from({ length: n }, () => el('span')));
    bar.style.setProperty('--n', String(n)); // CSP: CSSOM
    [...bar.children].forEach((s, i) => { s.className = i + 1 < now ? 'done' : i + 1 === now ? 'now' : ''; });
    if (step === 0) return;
    $('step-name').textContent = t('stepName.' + step);
    const choosingVeto = v.state === 'VETO' && v.phase && (!v.self.submitted || editing);
    $('step-count').textContent = choosingVeto ? (draft.vetoStep === 'EXCLUDE' ? '2/2' : '1/2')
      : v.phase && PHASE_STATES.includes(v.state) ? t('progress', { done: v.submittedCount, total: v.participantCount }) : '';
  }
  let reasonSteps = null;

  /** 사람 목록 (시안 02 '들어온 사람'): 이니셜·접속 점·방장/나 배지, 오른쪽에 접속 또는 제출 상태. */
  function renderMembers(v) {
    const ul = $('people-list');
    if (!ul) return;
    const counts = {};
    v.members.forEach((m) => { counts[m.nickname] = (counts[m.nickname] || 0) + 1; });
    const showSubmit = !!v.phase && PHASE_STATES.includes(v.state);
    ul.replaceChildren();
    for (const m of v.members) {
      const me = m.id === v.self.participantId;
      const state = showSubmit ? el('span', { class: 'state' + (m.submitted ? ' done' : ''), text: t(m.submitted ? 'member.done' : 'member.choosing') })
        : el('span', { class: 'state', text: m.online ? t('online') : t('offline') });
      ul.append(el('li', { class: 'who-row' },
        el('span', { class: 'avatar' + (me ? ' me' : ''), 'aria-hidden': 'true', text: [...m.nickname][0] || '?' },
          el('i', { class: 'dot' + (m.online ? '' : ' off') })),
        el('span', { class: 'grow' }, el('b', { text: m.nickname + (counts[m.nickname] > 1 ? ' #' + m.joinOrder : '') }),
          m.host ? el('span', { class: 'badge host', text: t('host') }) : null,
          me ? el('span', { class: 'badge', text: t('you') }) : null),
        state));
    }
    if (v.state === 'LOBBY') {
      ul.append(el('li', { class: 'who-row waiting' }, el('span', { class: 'avatar dashed', 'aria-hidden': 'true' }),
        el('span', { class: 'grow', text: t('people.more') })));
    }
  }
  /** 사람 목록 묶음. render()가 내용을 채운다. */
  const peopleBlock = (v) => el('section', { class: 'section' },
    el('div', { class: 'block-head' }, el('h2', { class: 'h2', text: t('people.title') }),
      el('span', { class: 'small muted', id: 'people-count', text: t('people.count', { n: v.participantCount }) })),
    el('ul', { class: 'list panel people', id: 'people-list' }));

  // 방 설정 시트 (방장·대기실)
  function openSettings() {
    $('settings').hidden = false; $('settings-scrim').hidden = false;
    $('title-input').focus({ preventScroll: true });
  }
  function closeSettings() {
    if ($('settings').hidden) return;
    $('settings').hidden = true; $('settings-scrim').hidden = true;
  }

  function renderStage(v) {
    const stage = $('stage');
    stage.replaceChildren();
    if ($('room-toast')) $('room-toast').hidden = true; // 앞 단계 안내가 다음 화면에 남지 않게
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
    const canClose = v.self.host && v.phase && PHASE_STATES.includes(v.state)
      && v.submittedCount >= 1 && v.submittedCount < v.participantCount;
    if (canClose) bar.append(button(t('closeEarly'), () => confirmClose(v), 'quiet'));
  }

  /** 조기 마감 확인: 미제출 인원과 효과를 보여 주고, 연 뒤 단계가 바뀌었으면 마감하지 않는다. */
  function confirmClose(v) {
    const phaseId = v.phaseId;
    const dlg = el('dialog', { class: 'confirm', 'aria-labelledby': 'close-title' });
    const go = button(t('closeEarly.go'), () => {
      dlg.close();
      if (!view || view.phaseId !== phaseId) { setStatus(t('stale')); return; }
      act(() => Api.post(R + '/phases/' + phaseId + '/close', { confirm: true }));
    }, 'primary');
    const wait = button(t('closeEarly.wait'), () => dlg.close(), 'secondary');
    dlg.append(el('h2', { id: 'close-title', text: t('closeEarly.title', { n: v.participantCount - v.submittedCount }) }),
      el('p', { class: 'muted', text: t('closeEarly.lead') }), el('div', { class: 'dock-row' }, wait, go));
    dlg.addEventListener('close', () => dlg.remove());
    document.body.append(dlg);
    dlg.showModal();
    wait.focus();
  }

  /**
   * 제출 뒤 기다리는 화면 (시안 00 '제출 후 기다림' + UI-18): 완료 표시·제출 인원 막대가 먼저,
   * 내 선택은 접어 둔 칩으로(나만 보임), 그 아래 사람별 제출 상태. groups: [{ label, items: [이름] }].
   */
  function waitScreen(stage, v, groups, onEdit, extra) {
    const panel = el('div', { class: 'panel wait' },
      el('span', { class: 'seal', 'aria-hidden': 'true' }, icon('check')),
      el('h1', { class: 'h1', text: t('wait.title') }),
      el('p', { class: 'muted', id: 'wait-left', text: waitLeft(v) }),
      meterEl(v.submittedCount / Math.max(1, v.participantCount), 'wait-meter'),
      el('p', { class: 'count-line', id: 'wait-count', text: t('progress', { done: v.submittedCount, total: v.participantCount }) }));
    if (extra) panel.append(extra);
    if (groups) {
      const box = el('details', { class: 'mine' }, el('summary', { text: t('wait.mine') }));
      const filled = groups.filter((g) => g.items.length);
      if (!filled.length) box.append(el('p', { class: 'muted small', text: t('wait.mineNone') }));
      for (const g of filled) {
        box.append(el('p', { class: 'mine-label', text: g.label }),
          el('div', { class: 'chips' }, ...g.items.map((name) => el('span', { class: 'mine-chip', text: name }))));
      }
      panel.append(box);
    }
    if (onEdit) panel.append(el('p', { class: 'muted small', text: t('lockedHint') }));
    stage.append(panel, peopleBlock(v));
    setActions(onEdit ? button(t('editBallot'), onEdit, 'secondary block') : null);
  }
  function waitLeft(v) {
    const left = v.participantCount - v.submittedCount;
    return left > 0 ? t('wait.left', { n: left }) : t('wait.all');
  }
  const nameList = (ids) => ids.map((id) => { const m = menuById(id); return m ? menuName(m) : '?'; });
  function setActions(...buttons) {
    primaryActions = buttons.filter(Boolean);
    renderActions(view);
  }

  // ------------------------------------------------------------ 대기실 (시안 02)

  function startNote(v) {
    if (!v.self.host) return t('waitHost');
    if (v.participantCount < minMembers) return t('startHint', { min: minMembers });
    return t('startNote') + ' ' + t('startNow', { n: v.participantCount });
  }

  async function copy(text, ok) {
    try { await navigator.clipboard.writeText(text); toast(ok); } catch (e) { toast(t('copyFailed')); }
  }

  function stageLobby(stage, v) {
    // 초대: 링크 복사가 먼저, 코드는 접어 둔다 (시안 02, UI-07)
    const summary = el('summary', null, el('span', { text: t('invite.show') }), icon('down'));
    const codeBox = el('details', { class: 'code-toggle' }, summary,
      el('div', { class: 'code-box' }, el('span', { class: 'small muted', text: t('invite.code') }), el('b', { class: 'code', text: code }),
        el('button', { type: 'button', class: 'btn secondary small', onclick: () => copy(code, t('invite.codeCopied')) },
          icon('copy', 'sm'), document.createTextNode(t('invite.copyCode')))));
    codeBox.addEventListener('toggle', () => { summary.firstChild.textContent = t(codeBox.open ? 'invite.hide' : 'invite.show'); });
    stage.append(el('section', { class: 'invite' },
      el('h1', { class: 'h1', text: t('lobby.title') }), el('p', { class: 'lead', text: t('lobby.lead') }),
      el('button', { type: 'button', class: 'btn primary block', onclick: () => copy(location.origin + '/join/' + code, t('copied')) },
        icon('link'), document.createTextNode(t('invite.copyLink'))),
      codeBox), peopleBlock(v));
    if (v.self.host) {
      const csv = v.menus.filter((m) => m.origin === 'CSV').length;
      const desc = [v.groupId ? t('lobby.menusGroup') : t('lobby.menusDefault')];
      if (csv) desc.push(t('lobby.menusCsv', { n: csv }));
      stage.append(el('div', { class: 'panel setting-row' },
        el('span', { class: 'grow' }, el('b', { class: 'small', text: t('lobby.menus') }), el('span', { class: 'small muted', text: desc.join(', ') })),
        button(t('lobby.change'), openSettings, 'quiet small')));
      const start = button(t('start'), () => act(() => Api.post(R + '/start', { stateVersion: view.stateVersion })), 'primary block');
      start.disabled = v.participantCount < minMembers;
      setActions(start, el('p', { class: 'note-line', id: 'start-note', text: startNote(v) }));
    } else setActions(el('p', { class: 'note-line', id: 'start-note', text: startNote(v) }));
  }

  // 사진이 준비되기 전에는 음식 이모지와 접시 색(food-art.js)으로 표시한다. 이름을 경로 세그먼트로만 인코딩한다.
  function menuPhoto(m) {
    const placeholder = FoodArt.plate(el('span', { class: 'menu-photo' }));
    // img는 불러온 뒤에야 화면에 붙으므로 loading=lazy를 쓰면 브라우저가 영영 불러오지 않는다.
    const img = el('img', { alt: '' });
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
      waitScreen(stage, v, [{ label: t('wait.mySuggest'), items: nameList(mine) }], () => {
        draft.suggest = [...mine]; draft.custom = []; editing = true; stageKey = null; render(view);
      });
      return;
    }
    if (!GRID_TABS.includes(draft.category) && !EXTRA_TABS[draft.category]) draft.category = GRID_TABS[0];

    const total = () => draft.suggest.length + draft.custom.length;
    const dismissed = dismissedPast();
    const tabs = el('div', { class: 'chips tabs', role: 'tablist', 'aria-label': t('suggest.tabs') });
    const grid = el('div', { class: 'menu-grid', role: 'tabpanel', 'aria-label': t('suggest.tabs') });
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
    const summary = el('div', { class: 'picks', 'aria-live': 'polite', 'aria-label': t('wait.mySuggest') });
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
      else if (total() >= 3) { toast(t('suggest.max')); return false; }
      else draft.suggest.push(m.id);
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
      // 내가 이 계열에서 다른 종류를 골랐으면 내 화면의 카드만 그 메뉴로 보인다 (UI-10, 서버의 기본 카드는 그대로)
      // 시안 03: 계열 카드는 이름 그대로 두고 사진과 '물냉면 고름'으로 고른 종류를 보인다
      const shown = picked && picked !== m.id ? menuById(picked) || m : m;
      const sub = options.length && picked ? el('span', { class: 'sub', text: t('expand.picked', { name: menuName(shown) }) })
        : options.length ? el('span', { class: 'sub kinds' }, icon('stack', 'xs'), document.createTextNode(t('expand.kinds', { n: options.length }))) : null;
      return el('button', {
        type: 'button', class: 'menu-card' + (options.length ? ' family' : '') + (past ? ' past-excluded' : '') + (extraClass ? ' ' + extraClass : ''),
        'data-menu-id': m.id, 'aria-pressed': String(!!picked),
        'aria-expanded': options.length ? String(openFamily === m.family) : null, onclick,
      }, menuPhoto(shown), el('span', { class: 'menu-name', text: menuName(m) }), sub,
        past ? el('span', { class: 'sub past-label', text: t('pastExcluded') }) : null);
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
          // 한 번 누르면 고르고 바로 닫는다 (UI-11). 한도에 걸리면 닫지 않고 안내만.
          onclick: () => { if (pick(o)) closeFamily(); },
        }, menuPhoto(o), el('span', { class: 'menu-name', text: menuName(o) })));
      }
      panel.replaceChildren(el('span', { class: 'grabber', 'aria-hidden': 'true' }),
        el('div', { class: 'block-head' }, el('h2', { class: 'h2', text: t('expand.title') }), el('span', { class: 'small muted', text: t('expand.one') })),
        list, button(t('expand.ok'), closeFamily, 'primary block'));
      panel.hidden = false; scrim.hidden = false;
      if (sheetFor !== openFamily) { sheetFor = openFamily; panel.querySelector('button').focus({ preventScroll: true }); }
    }

    function renderTabs() {
      // 탭 옆 숫자: 그 분류에서 내가 고른 개수 (시안 03 '한식 2')
      const pickedIn = (k) => (k === 'ADDED' ? draft.custom.length : 0)
        + draft.suggest.filter((id) => { const x = menuById(id); return x && homeOf(v, x).tab === k; }).length;
      tabs.replaceChildren(...visibleTabs().map((k) => {
        const n = pickedIn(k);
        return el('button', {
          type: 'button', class: 'chip', role: 'tab', 'aria-selected': String(draft.category === k),
          'aria-pressed': String(draft.category === k), onclick: () => { draft.category = k; refresh(); },
        }, document.createTextNode(t('tab.' + k)), n ? el('span', { class: 'n', text: String(n) }) : null);
      }));
    }

    function renderGrid() {
      const list = tabMenus(v, draft.category);
      const cards = list.map((m) => card(m, () => onCard(m)));
      if (draft.category === 'ADDED') {
        for (const c of draft.custom) {
          cards.push(el('div', { class: 'menu-card static', 'aria-pressed': 'true' },
            FoodArt.plate(el('span', { class: 'menu-photo' })), el('span', { class: 'menu-name', text: c.customName }),
            el('span', { class: 'sub', text: t('add.customLabel') })));
        }
      }
      grid.replaceChildren(...cards);
      if (!cards.length) grid.append(el('p', { class: 'muted empty-note', text: t('suggest.emptyTab') }));
    }

    function renderSummary() {
      // 시안 03 하단: 고른 메뉴 칩(이름: 위치로 이동, ×: 해제) + 남은 칸 + '고르기 완료 n/3'
      summary.replaceChildren();
      const chip = (label, onShow, onRemove) => el('span', { class: 'pick-chip' },
        el('button', { type: 'button', class: 'link', text: label, onclick: onShow }),
        el('button', { type: 'button', class: 'remove', 'aria-label': t('suggest.remove', { name: label }), onclick: onRemove }, icon('x')));
      for (const id of draft.suggest) {
        const m = menuById(id);
        if (m) summary.append(chip(menuName(m), () => reveal(m), () => unpick(id)));
      }
      draft.custom.forEach((choice) => summary.append(chip(choice.customName, () => { draft.category = 'ADDED'; refresh(); },
        () => { draft.custom = draft.custom.filter((x) => x !== choice); refresh(); })));
      const left = 3 - total();
      if (left > 0 && total() > 0) summary.append(el('span', { class: 'pick-chip slot', text: t('suggest.slot', { n: left }) }));
      summary.hidden = total() === 0;
      if (total()) setLabel(submit, t('suggest.done'), total() + '/3'); else setLabel(submit, t('suggest.none'));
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
    const recent = recentMenus.length ? el('section', { class: 'recent', 'aria-label': t('recent.title') },
      el('h2', { class: 'h2', text: t('recent.title') }), el('div', { class: 'menu-grid' })) : null;
    function renderRecent() {
      if (recent) recent.lastChild.replaceChildren(...recentMenus.map((m) => card(m, () => onCard(m))));
    }

    function refresh() {
      renderTabs(); renderGrid(); renderPanel(); renderSummary(); renderRecent();
    }

    // 배치: 제목·안내·검색 → 지난번 메뉴 → 탭 → 카드 (시안 03, UX U05)
    const search = addMenuBox((choice) => {
      if (choice.menuId) {
        const m = menuById(choice.menuId);
        if (!m) return;
        if (v.pastExcludedIds.includes(m.id) && !dismissed.has(m.id)) dismissPast(m.id);
        // 방에 있는 메뉴(그리드 카드·펼치기 후보·CSV·모임)는 그 위치에서 고르고 보여 준다
        if (pick(m)) reveal(m);
        return;
      }
      if (draft.custom.some((c) => c.customName === choice.customName)) return;
      if (total() >= 3) { toast(t('suggest.max')); return; }
      draft.custom.push(choice);
      draft.category = 'ADDED';
      refresh();
    });
    stage.append(stageHead(t('suggest.title'), t('suggest.lead'), ...search), ...(recent ? [recent] : []),
      el('section', { class: 'section' }, tabs, grid));
    refresh();
    // 선택 칩과 확정 버튼은 스크롤과 상관없이 하단 고정 영역에 (UX U02, U05)
    setActions(summary, submit);
  }

  /** '다른 메뉴 추가': 카탈로그·별칭 검색 → 없으면 분류를 골라 직접 추가 */
  function addMenuBox(onPick) {
    const input = el('input', { type: 'search', maxlength: '60', placeholder: t('add.placeholder'), 'aria-label': t('add.placeholder') });
    const results = el('ul', { class: 'add-results', 'aria-live': 'polite' });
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
          results.append(el('li', { class: 'hint', text: t('add.noResult') }),
            el('li', { class: 'custom-row' }, category, button(t('add.custom', { name: q }), () => {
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
    return [el('label', { class: 'field' }, icon('search'), input), results];
  }

  // ------------------------------------------------------------ 1차 빈 제안

  function stageNoSuggest(stage, v) {
    stage.append(stageHead(t('noSuggest.lead')));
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
      waitScreen(stage, v, [{ label: t('mine.dislike'), items: nameList(dislikes) },
        { label: t('mine.exclude'), items: nameList(excludes) }], () => {
        draft.dislikes = mine.map((x) => x.menuId);
        draft.excludes = excludes;
        draft.vetoStep = 'DISLIKE';
        editing = true; stageKey = null; render(view);
      });
      return;
    }
    // 후보 순서를 따르고, 후보가 아닌 값은 버린다 (재접속·후보 변경 대비)
    draft.dislikes = v.candidateIds.filter((id) => draft.dislikes.includes(id) && !v.mySuggestions.includes(id));
    draft.excludes = draft.dislikes.filter((id) => draft.excludes.includes(id));
    if (draft.vetoStep === 'EXCLUDE' && draft.dislikes.length) vetoExcludeStep(stage, v);
    else vetoDislikeStep(stage, v);
  }

  function rerenderStage() { stageKey = null; render(view); window.scrollTo(0, 0); }

  /** 의견 카드: 별로는 흑백 + '별로' 띠, 꼭 빼기는 빨간 '빼' 도장 (시안 04·05). 상태는 모양·글자로도 알린다. */
  function opinionCard(m, pressed, kind, onclick) {
    const photo = menuPhoto(m);
    const card = el('button', { type: 'button', class: 'menu-card no-sticker', 'data-menu-id': m.id, onclick },
      photo, el('span', { class: 'menu-name', text: menuName(m) }));
    card.setOn = (on) => {
      card.className = 'menu-card no-sticker' + (on ? ' ' + kind : '');
      card.setAttribute('aria-pressed', String(on));
      photo.querySelectorAll('.meh-band, .stamp').forEach((x) => x.remove());
      if (on && kind === 'disliked') photo.append(el('span', { class: 'meh-band', text: t('dislike.tag') }));
      if (on && kind === 'excluded') photo.append(el('span', { class: 'stamp', 'aria-hidden': 'true' }, el('b', { text: t('exclude.stamp') })));
    };
    card.setOn(pressed);
    return card;
  }

  function vetoDislikeStep(stage, v) {
    draft.vetoStep = 'DISLIKE';
    stage.append(stageHead(t('dislike.title'), t('dislike.lead')));
    const grid = el('div', { class: 'menu-grid opinion-grid' });
    for (const id of v.candidateIds) {
      const m = menuById(id);
      if (v.mySuggestions.includes(id)) continue; // 내 제안은 고를 수 없으므로 보이지 않는다 (UI-15, 서버도 거부)
      const card = opinionCard(m, draft.dislikes.includes(id), 'disliked', () => {
        if (draft.dislikes.includes(id)) {
          draft.dislikes = draft.dislikes.filter((x) => x !== id);
          draft.excludes = draft.excludes.filter((x) => x !== id); // X ⊆ D 유지
        } else {
          draft.dislikes.push(id);
        }
        card.setOn(draft.dislikes.includes(id));
        refresh();
      });
      grid.append(card);
    }
    stage.append(grid.children.length ? grid : el('p', { class: 'muted empty-note', text: t('dislike.empty') }));

    const next = button('', () => {
      if (!draft.dislikes.length) { submitVetoes(v); return; } // 불호가 없으면 둘째 화면 생략
      draft.vetoStep = 'EXCLUDE'; rerenderStage();
    }, 'primary block');
    function refresh() {
      const n = draft.dislikes.length;
      // V4 §10/V2: 하나도 안 고르면 바로 제출되므로 '선택 없이 완료', 고르면 다음 단계로
      setLabel(next, n ? t('dislike.go') : t('dislike.none'), n ? t('countN', { n }) : '');
    }
    refresh();
    setActions(next);
  }

  function vetoExcludeStep(stage, v) {
    stage.append(stageHead(t('exclude.title'), t('exclude.warn') + ' ' + t('exclude.lead')));
    const grid = el('div', { class: 'menu-grid opinion-grid' });
    for (const id of draft.dislikes) {
      const m = menuById(id);
      const card = opinionCard(m, draft.excludes.includes(id), 'excluded', () => {
        if (draft.excludes.includes(id)) draft.excludes = draft.excludes.filter((x) => x !== id);
        else draft.excludes.push(id);
        card.setOn(draft.excludes.includes(id));
        doneLabel();
      });
      grid.append(card);
    }
    stage.append(grid, el('p', { class: 'note' }, icon('info'), el('span', { text: t('veto.private') })));

    const back = button(t('exclude.back'), () => { draft.vetoStep = 'DISLIKE'; rerenderStage(); }, 'secondary back');
    const done = button('', () => submitVetoes(v), 'primary');
    function doneLabel() { done.textContent = t(draft.excludes.length ? 'exclude.done' : 'exclude.doneNone'); }
    doneLabel();
    setActions(el('div', { class: 'dock-row' }, back, done));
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
    const kinds = f && f.menuIds.length > 1 ? el('span', { class: 'sub', text: t('tie.kinds', { list: names(f.menuIds) }) }) : null;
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
    stage.append(stageHead(t('tie.title', { n: v.candidateIds.length }), t('tie.lead')), tiedGrid(v));
    const mine = v.myBallot && v.myBallot.method;
    const options = el('div', { class: 'method-options', role: 'group', 'aria-label': t('tie.methodLabel') });
    for (const m of ['REVOTE', 'RANDOM', 'END']) {
      options.append(el('button', {
        type: 'button', class: 'method-option', 'aria-pressed': String(mine === m),
        onclick: () => { if (mine !== m) submitBallot(v, { method: m }); },
      }, el('strong', { text: t('tie.method.' + m) }), el('small', { text: t('tie.methodHint.' + m) })));
    }
    stage.append(el('section', { class: 'section' }, v.phaseDueAt ? deadlineEl(v.phaseDueAt) : null, options,
      el('p', { class: 'muted small', text: mine ? t('tie.voted') : t('tie.rule') })));
    setActions();
  }

  function stageMajority(stage, v) {
    if (v.self.submitted && !editing) {
      waitScreen(stage, v, [{ label: t('wait.myVote'), items: [familyLabel(v, v.myBallot.menuId)] }], () => {
        draft.majority = v.myBallot.menuId; editing = true; stageKey = null; render(view);
      }, v.phaseDueAt ? deadlineEl(v.phaseDueAt) : null);
      return;
    }
    stage.append(stageHead(t('runoff.title'), t('majority.lead'), v.phaseDueAt ? deadlineEl(v.phaseDueAt) : null));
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
    stage.append(stageHead(t('fail.title')));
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
          el('span', { class: 'sub', text: t('fail.counts', { p: proposed[id] || 0, d: count('PREFERENCE'), x: count('CANNOT_EAT') }) })));
      }
    }).catch(() => {});
    const mine = v.myBallot && v.myBallot.method;
    const options = el('div', { class: 'method-options two', role: 'group', 'aria-label': t('fail.ask') });
    for (const m of ['RETRY', 'END']) {
      options.append(el('button', {
        type: 'button', class: 'method-option', 'aria-pressed': String(mine === m),
        onclick: () => { if (mine !== m) submitBallot(v, { method: m }); },
      }, el('strong', { text: t('fail.method.' + m) })));
    }
    stage.append(el('section', { class: 'section' }, el('h2', { class: 'h2', text: t('fail.ask') }),
      v.phaseDueAt ? deadlineEl(v.phaseDueAt) : null, options,
      el('p', { class: 'muted small', text: mine ? t('tie.voted') : t('fail.rule') })));
    setActions();
  }

  /**
   * 이유 화면 (U09): 배정된 질문만 한 화면에 하나씩. 분절 진행 표시, 의견 종류, 사진, 큰 음식명, 회색 안내,
   * 사각 체크박스. 절대 제외의 CHECK 이유는 부모를 고르면 추가 체크가 나타난다(기본 미선택). 선택 후 재정렬 없음.
   */
  function stageReasons(stage, v) {
    const qs = v.reasonQuestions || [];
    reasonSteps = null;
    if (v.self.submitted && !editing) {
      waitScreen(stage, v, null, qs.length ? () => { editing = true; stageKey = null; render(view); } : null);
      return;
    }
    if (!qs.length) {
      stage.append(stageHead(t('reason.doneTitle'), t('reason.none')));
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
    reasonSteps = { total: qs.length, now: step + 1 }; // 상단 막대를 질문 수만큼 (시안 06)

    const m = menuById(q.menuId) || q;
    stage.append(el('section', { class: 'question', role: 'group', 'aria-label': t('reason.progress', { n: step + 1, total: qs.length }) },
      el('span', { class: 'kind ' + q.opinion, text: t('reason.kind.' + q.opinion) }),
      menuPhoto(m), el('h1', { class: 'h1', text: menuName(q) }),
      el('p', { class: 'small muted', text: t('reason.lead') })));

    const list = el('fieldset', { class: 'checks' }, el('legend', { class: 'sr-only', text: menuName(q) }));
    const next = button('', () => {
      if (step < qs.length - 1) { draft.reasonStep = step + 1; rerenderStage(); return; }
      const answers = qs.map((x) => ({ menuId: x.menuId, reasons: draft.reasons[x.menuId] || [], strict: draft.strict[x.menuId] || [] }))
        .filter((a) => a.reasons.length);
      draft.reasons = null;
      reasonSteps = null;
      submitBallot(v, { answers });
    }, 'primary');
    const updateNext = () => {
      const last = step === qs.length - 1;
      if (picked.length) setLabel(next, t(last ? 'reason.send' : 'reason.next'), String(picked.length));
      else next.textContent = t(last ? 'reason.skipSubmit' : 'reason.skip');
    };
    const check = (checked, text, cls) => {
      const box = el('input', { type: 'checkbox', checked });
      return [el('label', { class: 'check' + (cls ? ' ' + cls : '') }, box, el('span', { class: 'box', 'aria-hidden': 'true' }), el('span', { text })), box];
    };
    for (const o of q.options) {
      const [row, box] = check(picked.includes(o.reasonId), (EN && o.labelEn) ? o.labelEn : o.label);
      list.append(row);
      let sub = null;
      if (o.strictLabel) {
        const [subRow, subBox] = check(strict.includes(o.reasonId), (EN && o.strictLabelEn) ? o.strictLabelEn : o.strictLabel, 'sub');
        sub = subRow;
        sub.hidden = !picked.includes(o.reasonId);
        subBox.addEventListener('change', () => {
          const i = strict.indexOf(o.reasonId);
          if (subBox.checked && i < 0) strict.push(o.reasonId);
          if (!subBox.checked && i >= 0) strict.splice(i, 1);
        });
        list.append(sub);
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
    }
    stage.append(list);
    updateNext();
    const prev = step > 0 ? button(t('reason.prev'), () => { draft.reasonStep = step - 1; rerenderStage(); }, 'secondary back') : null;
    setActions(el('div', { class: 'dock-row' }, prev, next));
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
      waitScreen(stage, v, [{ label: t('wait.picked'), items: nameList(mine) }], () => {
        draft.suggest = [...mine]; editing = true; stageKey = null; render(view);
      });
      return;
    }
    const all = rec.groups.flatMap((g) => g.cards.map((c) => c.menuId));
    const cards = new Map();
    const submit = button('', () => submitBallot(v, { recommendationIds: draft.suggest }), 'primary block');
    const allBox = el('input', { type: 'checkbox' });
    const update = () => {
      cards.forEach((c, id) => c.setAttribute('aria-pressed', String(draft.suggest.includes(id))));
      allBox.checked = all.length > 0 && all.every((id) => draft.suggest.includes(id));
      setLabel(submit, t('recommend.done'), draft.suggest.length ? t('countN', { n: draft.suggest.length }) : '');
      submit.disabled = !draft.suggest.length;
    };
    allBox.addEventListener('change', () => { draft.suggest = allBox.checked ? [...all] : []; update(); });
    // 시안 07: 제목·안내 → 전체 선택(오른쪽) → 이유 문장별 카드 묶음 → 확인 필요 안내
    stage.append(stageHead(t('recommend.title'), t('recommend.lead') + ' ' + t('recommend.pick'),
      el('label', { class: 'check select-all' }, allBox, el('span', { class: 'box', 'aria-hidden': 'true' }), el('span', { text: t('recommend.all') }))));
    let anyCheck = false;
    for (const g of rec.groups) {
      const grid = el('div', { class: 'menu-grid' });
      for (const c of g.cards) {
        const m = menuById(c.menuId);
        if (!m) continue;
        const unconfirmed = (EN ? c.unconfirmedEn : c.unconfirmed) || [];
        if (unconfirmed.length) anyCheck = true;
        const card = el('button', { type: 'button', class: 'menu-card', 'aria-pressed': 'false', 'data-menu-id': c.menuId,
          onclick: () => {
            const i = draft.suggest.indexOf(c.menuId);
            if (i >= 0) draft.suggest.splice(i, 1); else draft.suggest.push(c.menuId);
            update();
          } }, menuPhoto(m), el('span', { class: 'menu-name', text: menuName(m) }),
        unconfirmed.length ? el('span', { class: 'sub confirm-note', text: t('recommend.check', { list: unconfirmed.join(', ') }) }) : null);
        cards.set(c.menuId, card);
        grid.append(card);
      }
      stage.append(el('section', { class: 'rec-group' }, el('h2', { class: 'h2', text: groupTitle(g) }),
        el('p', { class: 'small muted', text: groupExplanation(g) }), grid));
    }
    if (anyCheck) stage.append(el('p', { class: 'note' }, icon('info'), el('span', { text: t('recommend.note') })));
    stage.append(el('p', { class: 'note' }, icon('info'), el('span', { text: t('recommend.caution') })));
    update();
    setActions(submit, button(t('recommend.none'), () => { draft.suggest = []; submitBallot(v, { recommendationIds: [] }); }, 'quiet'));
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

  /**
   * 동점 랜덤 (UI-23): 서버가 정한 결과를 3·2·1 뒤 짧은 룰렛으로 보여 준다. 시간은 서버 revealAt 기준이라
   * 모든 기기가 같은 순간에 같은 결과에 닿는다. 이미 지난 부분은 건너뛰고, 재추첨은 없다.
   */
  const SPIN_MS = 2600, AFTER_MS = 1400;
  function stageRandomReveal(stage, v, r) {
    const winnerName = label(r.winnerId);
    const at = Date.parse(r.revealAt);
    const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
    const head = el('p', { class: 'kicker reveal-kicker', text: t('reveal.random') });
    const count = el('p', { class: 'reveal-count', 'aria-live': 'assertive' });
    const canvas = el('canvas', { class: 'game-canvas', 'aria-label': winnerName, hidden: true });
    const result = el('p', { class: 'final-menu reveal-winner', hidden: true, text: t('reveal.winner', { name: winnerName }) });
    stage.append(el('section', { class: 'reveal' }, head, count, canvas, result));
    setActions();
    const slices = r.wheel.map((x) => ({ label: label(x.menuId), weight: x.weight }));
    const idx = r.wheel.findIndex((x) => x.menuId === r.winnerId);
    const already = revealPlayed === r.winnerId;
    revealPlayed = r.winnerId;
    const wait = (ms) => new Promise((ok) => setTimeout(ok, Math.max(0, ms)));
    let done;
    revealHold = new Promise((ok) => { done = ok; });
    (async () => {
      if (!already && !reduce) {
        for (let n = 3; n >= 1; n--) {        // 3 → 2 → 1, 마지막 숫자가 revealAt에 끝난다
          const end = at - (n - 1) * 1000;
          if (serverNow() >= end) continue;
          count.textContent = String(n);
          count.classList.remove('pop'); void count.offsetWidth; count.classList.add('pop');
          await wait(end - serverNow());
        }
      }
      count.hidden = true;
      canvas.hidden = false;
      const left = already || reduce ? 0 : Math.min(SPIN_MS, at + SPIN_MS - serverNow());
      await Core.roulette(canvas, slices, idx, { durationMs: Math.max(0, left), seed: code + r.winnerId });
      result.hidden = false;
      await wait(already ? 0 : AFTER_MS);
    })().finally(() => {
      revealHold = null; done();
      if (heldView) { const hv = heldView; heldView = null; stageKey = null; render(hv); }
    });
  }

  function stageReveal(stage, v) {
    const g = v.game;
    const r = g.reveal;
    if (r.wheel && r.via === 'ROULETTE') { stageRandomReveal(stage, v, r); return; }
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
    // 결과 (시안 08·09): 위에는 결정된 메뉴가 주인공, 아래 dock에 저장·홈 행동. CSV는 결정 과정 아래 보조 링크.
    const account = root.dataset.account === 'true';
    const home = (cls) => el('a', { class: 'btn ' + cls, href: '/', text: t('result.home') });
    if (v.self.host && !v.groupId) {
      setActions(account ? el('p', { class: 'note-line', text: t('result.autoSaved') }) : null,
        el('a', { class: 'btn primary block', href: '/me/rooms/' + encodeURIComponent(code) + '/save', text: t('saveMeetup') }),
        home('quiet block'));
    } else if (v.self.host && v.groupId && account) {
      setActions(el('p', { class: 'saved' }, icon('check'), el('span', { text: t('result.savedGroup') })),
        el('div', { class: 'dock-row' },
          el('a', { class: 'btn secondary', href: '/groups/' + encodeURIComponent(v.groupId), text: t('result.viewGroup') }), home('primary')));
    } else {
      setActions(home('primary block'));
    }
    const csvHref = account ? '/api/me/rooms/' + encodeURIComponent(code) + '/result.csv'
      : v.self.host ? R + '/result.csv' : null;
    let r;
    try { ({ data: r } = await Api.get(R + '/result')); } catch (e) {
      handleError(e);
      stage.append(button(t('retry'), () => { stage.replaceChildren(); stageClosed(stage, v); }, 'block'));
      return;
    }
    const box = el('section', { class: 'result' });
    // 통합 결과 (RoomResults): 단독·공동 종료·전원/공동/부분 수용·미결정 (명세 §11)
    const res = r.result;
    const accepted = res && ['ALL_ACCEPTED', 'JOINT_ACCEPTED', 'PARTIAL_ACCEPTED'].includes(res.type);
    const itemName = (it) => (EN && it.nameEn) ? it.nameEn : it.name;
    const photoOf = (it, cls) => {
      const p = menuPhoto(menuById(it.menuId) || { name: it.photoName });
      if (cls) p.classList.add(cls);
      return p;
    };
    const proposed = {};
    for (const c of ((r.suggest && r.suggest.candidates) || [])) proposed[c.id] = c.count;
    const votes = {};
    for (const c of ((r.majority && r.majority.counts) || [])) votes[c.id] = c.count;
    const sum = (ids, map) => ids.reduce((n, id) => n + (map[id] || 0), 0);
    const idsOf = (it) => (it.menuIds && it.menuIds.length ? it.menuIds : [it.menuId]);
    // 계열 결과: 고른 종류와 제안한 사람 수 (시안 08의 '물냉면 2명 · 비빔냉면 1명')
    const variants = (it) => {
      if (!it.family || !it.menuIds || it.menuIds.length < 2) return null;
      const items = it.menuIds.filter((id) => proposed[id]).map((id) => el('li', null, el('b', { text: label(id) }),
        document.createTextNode(' ' + t('people.count', { n: proposed[id] }))));
      return items.length ? el('ul', { class: 'variants', 'aria-label': t('tie.kinds', { list: names(it.menuIds) }) }, ...items) : null;
    };
    // 숫자 요약: 실제로 저장된 값만 쓴다 (제안 수, 최종 투표 수, 함께 정한 사람)
    const tally = (it) => {
      const ids = idsOf(it);
      const cells = [[sum(ids, proposed), t('tally.want')]];
      if (r.majority) cells.push([sum(ids, votes), t('tally.votes')]);
      cells.push([res.members || (r.suggest && r.suggest.members) || 0, t('tally.members')]);
      const d = el('div', { class: 'tally', 'aria-label': itemName(it) }, ...cells.map(([n, l]) => el('div', null, el('b', { text: String(n) }), el('span', { text: l }))));
      d.style.setProperty('--n', String(cells.length));
      return d;
    };
    const choice = (it, withShare) => el('figure', { class: 'choice' }, photoOf(it),
      el('figcaption', null, el('b', { text: itemName(it) }),
        withShare ? el('span', { class: 'small muted', text: t('result.of', { n: it.accepted, total: res.members }) }) : null,
        withShare ? meterEl(it.accepted / Math.max(1, res.members)) : null,
        !withShare && it.family && it.menuIds.length > 1 ? el('span', { class: 'small muted', text: t('tie.kinds', { list: names(it.menuIds) }) }) : null));
    if (res && (res.type === 'ALL_ACCEPTED' || (!accepted && res.items.length === 1))) {
      // 단독 결정: '오늘의 메뉴' + 사진 + 이름이 화면의 주인공. 판정 방식은 결정 과정 안에서만 (UI-24)
      const it = res.items[0];
      box.append(el('p', { class: 'kicker', text: t('result.decided') }), photoOf(it, 'hero-photo'),
        el('h1', { class: 'dish', text: itemName(it) }));
      const vs = variants(it);
      if (vs) box.append(vs);
      if (res.type === 'ALL_ACCEPTED') {
        box.append(el('p', { class: 'saved' }, icon('check'), el('span', { text: t('result.allPicked', { n: res.members }) })));
      } else if (it.accepted != null) {
        box.append(el('p', { class: 'muted', text: t('result.accepted', { n: it.accepted, total: res.members }) }));
      } else {
        box.append(tally(it));
      }
    } else if (accepted) {
      const two = res.items.length === 2;
      const unanimous = ((r.recommendation && r.recommendation.counts) || []).filter((c) => c.count === res.members).length;
      box.append(el('h1', { class: 'h1', text: t(two ? 'result.twoTitle' : 'result.type.PARTIAL_ACCEPTED') }));
      if (two) {
        box.append(el('p', { class: 'lead', text: res.type === 'JOINT_ACCEPTED'
          ? t(unanimous > 2 ? 'result.jointOfMany' : 'result.joint') : t('result.partial') }));
      }
      box.append(el('div', { class: 'pair' + (two ? '' : ' many') }, ...res.items.map((it) => choice(it, true))));
    } else if (res && res.items.length) {
      // 공동 종료 등 여러 후보: 단독으로 만들지 않는다
      box.append(el('h1', { class: 'h1', text: t('result.type.' + res.type) }),
        el('div', { class: 'pair' + (res.items.length === 2 ? '' : ' many') }, ...res.items.map((it) => choice(it, false))));
    } else {
      // 미결정: 중립 식기 표시, 가짜 음식 없음 (U11)
      box.classList.add('undecided');
      box.append(el('span', { class: 'plate', 'aria-hidden': 'true' }, icon('plate')),
        el('h1', { class: 'h1', text: t('result.undecided') }),
        el('p', { class: 'lead', text: t('result.reason.' + (r.closeReason || 'NO_SUGGESTIONS')) }));
    }
    if (r.closeReason === 'RECOMMENDATION_FAILED' || r.closeReason === 'ALL_VETOED') {
      box.append(el('p', { class: 'note' }, icon('info'), el('span', { text: t('recommend.alternative') })));
    }
    stage.append(box);
    const process = processDetails(r, res);
    if (process) stage.append(process);
    if (csvHref) {
      stage.append(el('p', { class: 'result-more' }, el('a', { href: csvHref, download: '', class: 'csv-link' },
        icon('download'), el('span', { text: t('csv.download') }))));
    }
  }

  /** 결정 과정 (UI-25): 기본 접힘. 저장된 단계만 실제 수치로, 쉼표 나열 대신 메뉴별 줄. */
  function processDetails(r, res) {
    const ref = (x) => (EN && x.nameEn) ? x.nameEn : x.name;
    const body = [];
    const how = res && res.method && ['TIE_RANDOM', 'RUNOFF_RANDOM', 'MAJORITY_TIE_GAME', 'MAJORITY'].includes(res.method)
      ? t('result.how.' + res.method) : null;
    if (how) body.push(el('p', { class: 'how', text: how }));
    const row = (x, right, bar) => {
      const m = menuById(x.id);
      const photo = menuPhoto(m || { name: x.name });
      photo.classList.add('thumb');
      const name = el('span', { class: 'grow' }, el('b', { text: ref(x) }));
      if (bar != null) name.append(meterEl(bar));
      return el('li', { class: 'proc-row' }, photo, name, el('span', { class: 'proc-count', text: right }));
    };
    const section = (title, meta, ...content) => el('section', { class: 'proc-step' },
      el('h3', null, document.createTextNode(title), meta ? el('small', { text: meta }) : null), ...content);
    if (r.suggest) {
      const list = [...r.suggest.candidates].sort((a, b) => b.count - a.count);
      body.push(section(t('result.step.suggest'), t('result.joined', { done: r.suggest.submitted, total: r.suggest.members }),
        el('ul', { class: 'proc-list' }, ...list.map((c) => row(c, t('result.proposed', { n: c.count }))))));
    }
    if (r.veto) {
      body.push(section(t('result.step.veto'), t('result.joined', { done: r.veto.submitted, total: r.veto.members }),
        r.veto.survivors.length ? el('div', { class: 'chips' }, ...r.veto.survivors.map((x) => el('span', { class: 'mine-chip', text: ref(x) })))
          : el('p', { class: 'muted small', text: t('result.survivorsNone') })));
      const gone = r.veto.excluded.map((x) => {
        const n = (k) => (x.reasons[k] ? x.reasons[k].count : 0);
        const parts = [n('CANNOT_EAT') ? t('result.excludeCount', { n: n('CANNOT_EAT') }) : null,
          n('PREFERENCE') ? t('result.dislikeCount', { n: n('PREFERENCE') }) : null].filter(Boolean);
        return parts.length ? row(x, parts.join(' · ')) : null;
      }).filter(Boolean);
      if (gone.length) body.push(section(t('result.step.excluded'), null, el('ul', { class: 'proc-list' }, ...gone)));
    }
    if (r.majority) {
      const max = Math.max(1, ...r.majority.counts.map((c) => c.count));
      body.push(section(t('result.step.majority'), t('result.joined', { done: r.majority.submitted, total: r.majority.members }),
        el('ul', { class: 'proc-list' }, ...r.majority.counts.map((c) => row(c, t('result.votes', { n: c.count }), c.count / max)))));
    }
    if (r.game && r.game.supports && r.game.supports.length && res && res.method === 'GAME') {
      // 예전 방 안 게임 기록: 응원 수만 (지금 방에서는 새로 만들지 않는다)
      body.push(section(t('result.game', { type: t('game.' + r.game.type) }), null,
        el('ul', { class: 'proc-list' }, ...r.game.supports.map((c) => row(c, String(c.count))))));
    }
    if (res && ['TIE_RANDOM', 'RUNOFF_RANDOM', 'MAJORITY_TIE_GAME'].includes(res.method)) {
      body.push(section(t('result.step.random'), null, el('p', { class: 'muted small', text: t('result.randomNote') })));
    }
    if (!body.length) return null;
    return el('details', { class: 'process-box' }, el('summary', { text: t('result.processShow') }), ...body);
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
    $('back-home').setAttribute('aria-label', t('result.home'));
    $('settings-open').setAttribute('aria-label', t('settings'));
    $('settings-close').setAttribute('aria-label', t('close'));
    $('settings-title').textContent = t('settings');
    $('claim-lead').textContent = t('claimLead');
    $('claim-btn').textContent = t('claim');
    $('title-label').textContent = t('titleLabel');
    $('settings-save').textContent = t('save');
    $('group-label').textContent = t('room.group');
    $('csv-title').textContent = t('csv.title');
    $('csv-hint').textContent = t('csv.hint');
    $('csv-sample').textContent = t('csv.sample');
    $('csv-file-label').textContent = t('csv.file');
    $('csv-upload').textContent = t('csv.upload');
    $('csv-help-title').textContent = t('csv.help');
    const showFile = () => {
      const f = $('csv-file').files[0];
      $('csv-file-name').textContent = f ? f.name : t('csv.noFile');
      $('csv-upload').disabled = !f;
    };
    $('csv-file').addEventListener('change', showFile);
    showFile();
    $('csv-form').addEventListener('submit', uploadCsv);

    $('settings-open').addEventListener('click', openSettings);
    $('settings-close').addEventListener('click', closeSettings);
    $('settings-scrim').addEventListener('click', closeSettings);
    document.addEventListener('keydown', (ev) => { if (ev.key === 'Escape') closeSettings(); });
    $('claim-btn').addEventListener('click', () => act(() => Api.post(R + '/host-claims'), t('claimed')));
    $('settings-form').addEventListener('submit', (ev) => {
      ev.preventDefault();
      act(() => Api.put(R + '/settings', { title: $('title-input').value, stateVersion: view && view.stateVersion }), t('saved'));
    });

    heartbeat(); refresh(); startTimers();
  });
})();
