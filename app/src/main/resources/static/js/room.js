// 방 진행 화면: 상태 폴링·heartbeat, 대기실, 1차 제안, 2차 제외, 3차 방법·다수결, 결과
(function () {
  const root = document.getElementById('room');
  const code = root.dataset.code;
  const minMembers = Number(root.dataset.minMembers || 2);
  const R = '/api/rooms/' + encodeURIComponent(code);
  const $ = (id) => document.getElementById(id);
  const EN = t('lang') === 'en';

  const POLL_MS = 3000;       // 일반 상태 3초 (게임 진행은 4단계에서 1초)
  const HEARTBEAT_MS = 15000; // 명세 기본값

  let view = null;
  let stageKey = null;        // 단계가 실제로 바뀔 때만 다시 그린다 (선택 중인 내용 보존)
  let polling = false;
  let busy = false;
  let pollTimer = null;
  let heartbeatTimer = null;

  // 단계별 로컬 선택 상태 (phaseId 기준)
  let draft = { phaseId: null, suggest: [], custom: [], vetoes: {}, majority: null, category: 'ALL', vetoFilter: 'ALL' };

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
    view = v;
    $('state-label').textContent = t('state.' + v.state);
    $('room-title').textContent = v.title;
    document.title = v.title;
    $('member-count').textContent = t('members', { n: v.participantCount });
    renderMembers(v);
    $('claim-banner').hidden = !v.self.canClaimHost;

    const isLobbyHost = v.state === 'LOBBY' && v.self.host;
    $('settings').hidden = !isLobbyHost;
    if (isLobbyHost && document.activeElement !== $('title-input')) $('title-input').value = v.title;

    const hasPhase = !!v.phase && ['SUGGEST', 'VETO', 'MAJORITY'].includes(v.state);
    $('progress').hidden = !hasPhase;
    if (hasPhase) $('progress').textContent = t('progress', { done: v.submittedCount, total: v.participantCount });

    if (draft.phaseId !== v.phaseId) {
      draft = { phaseId: v.phaseId, suggest: [], custom: [], vetoes: {}, majority: null, category: 'ALL', vetoFilter: 'ALL' };
    }
    const key = [v.state, v.phaseId, v.self.submitted, v.self.host, v.menus.length,
      v.state === 'LOBBY' ? v.participantCount >= minMembers : ''].join('|');
    if (key !== stageKey) {
      stageKey = key;
      renderStage(v);
    }
    renderActions(v);
  }

  function renderMembers(v) {
    const counts = {};
    v.members.forEach((m) => { counts[m.nickname] = (counts[m.nickname] || 0) + 1; });
    const showSubmit = !!v.phase && ['SUGGEST', 'VETO', 'MAJORITY'].includes(v.state);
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
    }[v.state] || stageGame;
    fn(stage, v);
  }

  /** 하단 고정 버튼 영역. 단계 화면이 정한 주 버튼 + 방장 조기 마감. */
  let primaryActions = [];
  function renderActions(v) {
    const bar = $('actions');
    bar.replaceChildren(...primaryActions);
    const canClose = v.self.host && v.phase && ['SUGGEST', 'VETO', 'MAJORITY'].includes(v.state)
      && v.submittedCount >= 1 && v.submittedCount < v.participantCount;
    if (canClose) {
      bar.append(button(t('closeEarly'), () => {
        if (!confirm(t('closeEarlyConfirm'))) return;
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
    stage.append(el('p', { class: 'muted', text: hint }));
    if (v.self.host) {
      const start = button(t('start'), () => act(() => Api.post(R + '/start', { stateVersion: view.stateVersion })), 'primary block');
      start.disabled = v.participantCount < minMembers;
      setActions(start);
    } else setActions();
  }

  // ------------------------------------------------------------ 1차 후보 모으기

  function stageSuggest(stage, v) {
    if (v.self.submitted) {
      const mine = (v.myBallot && v.myBallot.menuIds) || [];
      stage.append(el('p', { text: mine.length ? t('suggest.mine', { list: names(mine) }) : t('suggest.mineNone') }),
        el('p', { class: 'muted', text: t('submittedWait') }));
      setActions();
      return;
    }
    stage.append(el('p', { text: t('suggest.lead') }));

    // 분류 필터
    const chips = el('div', { class: 'chips', role: 'group', 'aria-label': t('cat.ALL') });
    for (const c of ['ALL', 'KOREAN', 'CHINESE', 'JAPANESE', 'WESTERN', 'OTHER']) {
      chips.append(el('button', {
        type: 'button', class: 'chip', 'aria-pressed': String(draft.category === c), text: t('cat.' + c),
        onclick: () => { draft.category = c; stageKey = null; render(view); },
      }));
    }
    stage.append(chips);

    const counter = el('p', { class: 'muted', 'aria-live': 'polite' });
    const grid = el('div', { class: 'menu-grid' });
    const total = () => draft.suggest.length + draft.custom.length;
    const refreshCounter = () => {
      counter.textContent = t('suggest.selected', { n: total() });
      submit.textContent = total() ? t('suggest.submit', { n: total() }) : t('suggest.none');
    };
    for (const m of v.menus) {
      if (draft.category !== 'ALL' && m.category !== draft.category) continue;
      const card = el('button', {
        type: 'button', class: 'menu-card', 'aria-pressed': String(draft.suggest.includes(m.id)),
        onclick: () => {
          const i = draft.suggest.indexOf(m.id);
          if (i >= 0) draft.suggest.splice(i, 1);
          else if (total() >= 3) { setStatus(t('suggest.max')); return; }
          else draft.suggest.push(m.id);
          card.setAttribute('aria-pressed', String(draft.suggest.includes(m.id)));
          refreshCounter();
        },
      }, el('span', { text: menuName(m) }), el('small', { class: 'muted', text: t('cat.' + m.category) }));
      grid.append(card);
    }
    stage.append(grid);

    // 직접 추가한 (아직 방에 없는) 메뉴
    const customList = el('ul', { class: 'list' });
    const renderCustom = () => {
      customList.replaceChildren(...draft.custom.map((c, i) => el('li', { class: 'row' },
        el('span', { text: c.customName + ' · ' + t('cat.' + c.category) }),
        button('✕', () => { draft.custom.splice(i, 1); renderCustom(); refreshCounter(); }, 'small'))));
    };
    renderCustom();
    stage.append(customList, addMenuBox((choice) => {
      if (choice.menuId) {
        if (!draft.suggest.includes(choice.menuId)) {
          if (total() >= 3) { setStatus(t('suggest.max')); return; }
          draft.suggest.push(choice.menuId);
          const card = [...grid.children].find((c) => c.firstChild.textContent === choice.label);
          if (card) card.setAttribute('aria-pressed', 'true');
        }
      } else {
        if (total() >= 3) { setStatus(t('suggest.max')); return; }
        if (!draft.custom.some((c) => c.customName === choice.customName)) draft.custom.push(choice);
        renderCustom();
      }
      refreshCounter();
    }));

    stage.append(el('p', { class: 'muted small', text: t('lockedHint') }), counter);
    const submit = button('', () => {
      const menus = draft.suggest.map((id) => ({ menuId: id })).concat(draft.custom);
      act(() => Api.post(R + '/phases/' + v.phaseId + '/ballots', { menus }));
    }, 'primary block');
    refreshCounter();
    setActions(submit);
  }

  /** '다른 메뉴 추가': 카탈로그·별칭 검색 → 없으면 분류를 골라 직접 추가 */
  function addMenuBox(onPick) {
    const input = el('input', { type: 'search', maxlength: '60', placeholder: t('add.placeholder'), 'aria-label': t('add.placeholder') });
    const results = el('ul', { class: 'list results', 'aria-live': 'polite' });
    const category = el('select', { 'aria-label': t('add.category') },
      ...['KOREAN', 'CHINESE', 'JAPANESE', 'WESTERN', 'OTHER'].map((c) => el('option', { value: c, text: t('cat.' + c) })));
    let timer = null;
    let seq = 0;

    async function search() {
      const q = input.value.trim();
      results.replaceChildren();
      if (!q) return;
      const mySeq = ++seq;
      try {
        const { data } = await Api.get(R + '/catalog?q=' + encodeURIComponent(q));
        if (mySeq !== seq) return;
        for (const item of data.items.slice(0, 6)) {
          const label = (EN && item.nameEn) ? item.nameEn : item.name;
          results.append(el('li', null, button(label + ' · ' + t('cat.' + item.category), () => {
            onPick(item.inRoom ? { menuId: item.roomMenuId, label } : { customName: item.name, category: item.category });
            input.value = ''; results.replaceChildren();
          }, 'link')));
        }
        if (!data.exactMatch) {
          results.append(el('li', { class: 'muted small', text: t('add.noResult') }),
            el('li', { class: 'row' }, category, button(t('add.custom', { name: q }), () => {
              onPick({ customName: q, category: category.value });
              input.value = ''; results.replaceChildren();
            }, 'small')));
        }
      } catch (e) { handleError(e); }
    }
    input.addEventListener('input', () => { clearTimeout(timer); timer = setTimeout(search, 250); });
    return el('details', { class: 'card' }, el('summary', { text: t('add.title') }), input, results);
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

  // ------------------------------------------------------------ 2차 싫은 메뉴 빼기

  function stageVeto(stage, v) {
    if (v.self.submitted) {
      const mine = (v.myBallot && v.myBallot.vetoes) || [];
      stage.append(el('p', {
        text: mine.length ? t('veto.mine', { list: mine.map((x) => names([x.menuId]) + '(' + t('veto.' + x.reason) + ')').join(', ') })
          : t('veto.mineNone'),
      }), el('p', { class: 'muted', text: t('submittedWait') }));
      setActions();
      return;
    }
    stage.append(el('p', { text: t('veto.lead') }));

    const filters = el('div', { class: 'chips', role: 'group' });
    for (const f of ['ALL', 'MINE', 'VETOED']) {
      filters.append(el('button', {
        type: 'button', class: 'chip', 'aria-pressed': String(draft.vetoFilter === f),
        text: t('veto.filter.' + { ALL: 'all', MINE: 'mine', VETOED: 'vetoed' }[f]),
        onclick: () => { draft.vetoFilter = f; stageKey = null; render(view); },
      }));
    }
    stage.append(filters);

    const list = el('ul', { class: 'list veto-list' });
    const visible = v.candidateIds.filter((id) =>
      draft.vetoFilter === 'ALL' || (draft.vetoFilter === 'MINE' ? v.mySuggestions.includes(id) : !!draft.vetoes[id]));
    if (!visible.length) list.append(el('li', { class: 'muted', text: t('veto.empty') }));
    for (const id of visible) {
      const m = menuById(id);
      const group = el('div', { class: 'segmented', role: 'radiogroup', 'aria-label': menuName(m) });
      for (const reason of ['', 'PREFERENCE', 'CANNOT_EAT']) {
        const name = 'veto-' + id;
        const inputId = name + '-' + (reason || 'keep');
        const radio = el('input', { type: 'radio', name, id: inputId, value: reason, checked: (draft.vetoes[id] || '') === reason });
        radio.addEventListener('change', () => { if (reason) draft.vetoes[id] = reason; else delete draft.vetoes[id]; refresh(); });
        group.append(radio, el('label', { for: inputId, text: reason ? t('veto.' + reason) : t('veto.keep') }));
      }
      list.append(el('li', null, el('span', { class: 'name', text: menuName(m) }), group));
    }
    stage.append(list, el('p', { class: 'notice-box', text: t('veto.disclosure') }));

    const submit = button('', () => {
      const vetoes = Object.entries(draft.vetoes).map(([menuId, reason]) => ({ menuId, reason }));
      const msg = vetoes.length ? t('veto.confirm', { n: vetoes.length }) : t('veto.confirmNone');
      if (!confirm(msg)) return; // 2차만 확인창 (명세 §4)
      act(() => Api.post(R + '/phases/' + v.phaseId + '/ballots', { vetoes }));
    }, 'primary block');
    function refresh() { submit.textContent = Object.keys(draft.vetoes).length ? t('veto.submit') : t('veto.none'); }
    refresh();
    setActions(submit);
  }

  // ------------------------------------------------------------ 3차 방법 선택·다수결

  function stageChoose(stage, v) {
    stage.append(el('p', { text: t('choose.lead', { n: v.candidateIds.length }) }),
      el('ul', { class: 'list' }, ...v.candidateIds.map((id) => el('li', { text: names([id]) }))));
    if (v.self.host) {
      stage.append(el('p', { class: 'muted small', text: t('choose.majorityHint') }),
        el('p', { class: 'muted small', text: t('choose.gameHint') }));
      setActions(button(t('choose.majority'), () => act(() => Api.post(R + '/method', { method: 'MAJORITY' })), 'primary block'),
        button(t('choose.game'), () => act(() => Api.post(R + '/method', { method: 'GAME' })), 'block'));
    } else {
      stage.append(el('p', { class: 'muted', text: t('choose.wait') }));
      setActions();
    }
  }

  function stageMajority(stage, v) {
    if (v.self.submitted) {
      stage.append(el('p', { text: t('majority.mine', { name: names([v.myBallot.menuId]) }) }),
        el('p', { class: 'muted', text: t('submittedWait') }));
      setActions();
      return;
    }
    stage.append(el('p', { text: t('majority.lead') }));
    const list = el('div', { class: 'stack', role: 'radiogroup' });
    for (const id of v.candidateIds) {
      const inputId = 'maj-' + id;
      const radio = el('input', { type: 'radio', name: 'majority', id: inputId, value: id, checked: draft.majority === id });
      radio.addEventListener('change', () => { draft.majority = id; submit.disabled = false; });
      list.append(el('div', { class: 'radio-row' }, radio, el('label', { for: inputId, text: names([id]) })));
    }
    stage.append(list);
    const submit = button(t('majority.submit'), () =>
      act(() => Api.post(R + '/phases/' + v.phaseId + '/ballots', { menuId: draft.majority })), 'primary block');
    submit.disabled = !draft.majority;
    setActions(submit);
  }

  function stageGame(stage, v) {
    stage.append(el('p', { class: 'muted', text: t('game.todo', { list: names(v.candidateIds) }) }));
    setActions();
  }

  // ------------------------------------------------------------ 결과

  async function stageClosed(stage, v) {
    setActions(el('a', { class: 'btn primary block', href: '/rooms/new', text: t('result.newRoom') }),
      el('a', { class: 'btn block', href: '/', text: t('result.home') }));
    let r;
    try { ({ data: r } = await Api.get(R + '/result')); } catch (e) { handleError(e); return; }
    const box = el('div');
    if (r.decision) {
      box.append(el('p', { class: 'muted', text: t('result.decided') }),
        el('p', { class: 'final-menu', text: (EN && r.decision.nameEn) ? r.decision.nameEn : r.decision.name }),
        el('p', { class: 'muted small', text: t('result.method.' + r.decision.method) }));
    } else {
      box.append(el('p', { class: 'final-reason', text: t('result.reason.' + (r.closeReason || 'NO_SUGGESTIONS')) }));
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
    if (steps.children.length) box.append(el('h2', { text: t('result.process') }), steps);

    if (r.veto) {
      const details = el('details', { class: 'card' }, el('summary', { text: t('result.excluded') }));
      if (!r.veto.excluded.length) details.append(el('p', { class: 'muted', text: t('result.excludedNone') }));
      for (const x of r.veto.excluded) {
        const reasons = Object.entries(x.reasons).filter(([, g]) => g.count > 0)
          .map(([k, g]) => t('veto.' + k) + ' ' + g.count + ' (' + g.nicknames.join(', ') + ')');
        details.append(el('p', null, el('strong', { text: ref(x) }), el('span', { class: 'muted', text: ' · ' + reasons.join(' / ') })));
      }
      box.append(details);
    }
    stage.append(box);
  }

  // ------------------------------------------------------------ 서버 통신

  async function refresh() {
    if (polling || busy) return; // 요청 겹침 방지
    polling = true;
    try {
      const { data } = await Api.get(R);
      render(data);
      if (data.state === 'CLOSED') stopTimers();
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
      const { data } = await fn();
      stageKey = null;
      if (data) render(data);
      setStatus(okMessage || '');
    } catch (e) {
      handleError(e);
      stageKey = null;
    } finally {
      busy = false;
      refresh();
    }
  }

  function handleError(e) {
    if (e.status === 401) { location.href = '/join/' + encodeURIComponent(code); return; }
    if (e.code === 'STATE_CHANGED' || e.code === 'PHASE_CLOSED') { setStatus(t('stale')); return; }
    if (e.code === 'ROOM_CLOSED') { setStatus(t('closed')); stopTimers(); return; }
    setStatus(e.message || t('error'));
  }

  function heartbeat() { Api.post(R + '/heartbeat').catch(() => {}); }

  function startTimers() {
    stopTimers();
    pollTimer = setInterval(refresh, POLL_MS);
    heartbeatTimer = setInterval(heartbeat, HEARTBEAT_MS);
  }
  function stopTimers() { clearInterval(pollTimer); clearInterval(heartbeatTimer); }

  // 숨김 탭에서는 멈추고, 돌아오면 즉시 동기화
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) { stopTimers(); return; }
    if (view && view.state === 'CLOSED') return;
    heartbeat(); refresh(); startTimers();
  });

  document.addEventListener('DOMContentLoaded', () => {
    $('copy-link').textContent = t('copyLink');
    $('claim-lead').textContent = t('claimLead');
    $('claim-btn').textContent = t('claim');
    $('settings-summary').textContent = t('settings');
    $('title-label').textContent = t('titleLabel');
    $('settings-save').textContent = t('save');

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
