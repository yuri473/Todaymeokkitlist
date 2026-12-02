// 방 진행 화면: 상태 폴링, heartbeat, 대기실·방장 조작
(function () {
  const root = document.getElementById('room');
  const code = root.dataset.code;
  const minMembers = Number(root.dataset.minMembers || 2);
  const R = '/api/rooms/' + encodeURIComponent(code);
  const $ = (id) => document.getElementById(id);

  const POLL_MS = 3000;       // 일반 상태 3초 (게임 진행은 이후 1초)
  const HEARTBEAT_MS = 15000; // 명세 기본값

  let view = null;
  let polling = false;
  let pollTimer = null;
  let heartbeatTimer = null;

  function setStatus(msg) { $('status').textContent = msg || ''; }

  function el(tag, cls, text) {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined) e.textContent = text;
    return e;
  }

  // ------------------------------------------------------------ 렌더링

  function render(v) {
    view = v;
    $('state-label').textContent = t('state.' + v.state);
    $('room-title').textContent = v.title;
    document.title = v.title;
    $('member-count').textContent = t('members', { n: v.participantCount });

    // 참여자: 닉네임이 겹치면 입장 번호로 구분
    const counts = {};
    v.members.forEach((m) => { counts[m.nickname] = (counts[m.nickname] || 0) + 1; });
    const ul = $('members');
    ul.replaceChildren();
    for (const m of v.members) {
      const li = el('li');
      li.append(el('span', 'dot ' + (m.online ? 'on' : 'off'), ''));
      li.lastChild.setAttribute('aria-label', m.online ? t('online') : t('offline'));
      li.append(el('span', 'name', m.nickname + (counts[m.nickname] > 1 ? ' #' + m.joinOrder : '')));
      if (m.host) li.append(el('span', 'tag host', t('host')));
      if (m.id === v.self.participantId) li.append(el('span', 'tag', t('you')));
      ul.append(li);
    }

    $('claim-banner').hidden = !v.self.canClaimHost;

    const isLobbyHost = v.state === 'LOBBY' && v.self.host;
    $('settings').hidden = !isLobbyHost;
    if (isLobbyHost && document.activeElement !== $('title-input')) $('title-input').value = v.title;

    renderStage(v);
    renderActions(v);
  }

  function renderStage(v) {
    const stage = $('stage');
    stage.replaceChildren();
    if (v.state === 'LOBBY') {
      const hint = !v.self.host ? t('waitHost')
        : v.participantCount < minMembers ? t('startHint', { min: minMembers }) : t('readyToStart');
      stage.append(el('p', 'muted', hint));
    } else if (v.state === 'CLOSED') {
      stage.append(el('p', null, t('closed')));
    } else {
      stage.append(el('p', 'muted', t('nextStepTodo')));
    }
  }

  function renderActions(v) {
    const bar = $('actions');
    bar.replaceChildren();
    if (v.state === 'LOBBY' && v.self.host) {
      const btn = el('button', 'btn primary block', t('start'));
      btn.type = 'button';
      btn.disabled = v.participantCount < minMembers;
      btn.addEventListener('click', () => act(() => Api.post(R + '/start', { stateVersion: v.stateVersion })));
      bar.append(btn);
    }
  }

  // ------------------------------------------------------------ 서버 통신

  async function refresh() {
    if (polling) return; // 요청 겹침 방지
    polling = true;
    try {
      const { data } = await Api.get(R);
      render(data);
    } catch (e) {
      handleError(e);
    } finally {
      polling = false;
    }
  }

  async function act(fn, okMessage) {
    try {
      const { data } = await fn();
      if (data) render(data);
      setStatus(okMessage || '');
    } catch (e) {
      handleError(e);
      refresh();
    }
  }

  function handleError(e) {
    if (e.status === 401) { location.href = '/join/' + encodeURIComponent(code); return; }
    if (e.code === 'STATE_CHANGED') { setStatus(t('stale')); return; }
    if (e.code === 'ROOM_CLOSED') { setStatus(t('closed')); stopTimers(); return; }
    setStatus(e.message || t('error'));
  }

  function heartbeat() {
    Api.post(R + '/heartbeat').catch(() => {});
  }

  function startTimers() {
    stopTimers();
    pollTimer = setInterval(refresh, POLL_MS);
    heartbeatTimer = setInterval(heartbeat, HEARTBEAT_MS);
  }

  function stopTimers() {
    clearInterval(pollTimer);
    clearInterval(heartbeatTimer);
  }

  // 숨김 탭에서는 멈추고, 돌아오면 즉시 동기화
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) { stopTimers(); return; }
    heartbeat();
    refresh();
    startTimers();
  });

  // ------------------------------------------------------------ 이벤트

  document.addEventListener('DOMContentLoaded', () => {
    $('copy-link').textContent = t('copyLink');
    $('claim-lead').textContent = t('claimLead');
    $('claim-btn').textContent = t('claim');
    $('settings-summary').textContent = t('settings');
    $('title-label').textContent = t('titleLabel');
    $('settings-save').textContent = t('save');

    $('copy-link').addEventListener('click', async () => {
      const link = location.origin + '/join/' + code;
      try {
        await navigator.clipboard.writeText(link);
        setStatus(t('copied'));
      } catch (e) {
        setStatus(t('copyFailed'));
      }
    });

    $('claim-btn').addEventListener('click', () => act(() => Api.post(R + '/host-claims'), t('claimed')));

    $('settings-form').addEventListener('submit', (ev) => {
      ev.preventDefault();
      act(() => Api.put(R + '/settings', { title: $('title-input').value, stateVersion: view && view.stateVersion }),
        t('saved'));
    });

    heartbeat();
    refresh();
    startTimers();
  });
})();
