// 모임 상세 (UX V4 §6, 승인 시안 GROUP_DETAIL_APPROVED): 모임 아이콘·이름·멤버 수 → 아바타와 친구 초대 →
// 노란 '오늘 뭐 먹을까?'(누르면 모임 이름으로 대기실을 바로 만든다) → 함께한 메뉴(최근 몇 개).
// ⋯ 시트: 멤버, 친구 초대(모임장), 모임 메뉴 관리(20칸·교체·CSV·교체 추천), 모임 나가기(멤버).
// 주소 #records / #calendar 는 함께한 메뉴 전체 보기(검색·캘린더). 뒤로 가기로 돌아온다.
(function () {
  const root = document.getElementById('group');
  const id = root.dataset.id;
  const me = root.dataset.me;
  const G = '/api/groups/' + encodeURIComponent(id);
  const $ = (x) => document.getElementById(x);
  const EN = t('lang') === 'en';
  let data = null;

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
  const name = (m) => (EN && m.nameEn) ? m.nameEn : m.name;

  async function load() {
    try { ({ data } = await Api.get(G)); render(); } catch (e) { status(e.message); $('group-body').replaceChildren(btn(t('retry'), load, 'secondary block')); }
  }
  async function act(fn, ok) {
    try { const r = await fn(); if (r && r.data && r.data.menus) { data = r.data; render(); } else await load(); status(ok || ''); }
    catch (e) { status(e.message || t('error')); }
  }

  function icon(name) { return HistoryView.icon(name); }

  // 하단 시트 하나를 더보기·멤버·초대·모임 메뉴가 같이 쓴다. 열린 시트는 다시 그려도 유지한다.
  let sheetName = null, sheetOpener = null;
  function openSheet(which, from) { sheetOpener = from || document.activeElement; sheetName = which; renderSheet(); }
  function closeSheet() {
    sheetName = null; renderSheet();
    if (sheetOpener && document.contains(sheetOpener)) sheetOpener.focus({ preventScroll: true });
    sheetOpener = null;
  }
  function renderSheet() {
    const sheet = $('group-sheet');
    const scrim = $('group-scrim');
    if (!sheetName) { sheet.hidden = true; scrim.hidden = true; sheet.replaceChildren(); return; }
    const title = { more: data.name, members: t('group.membersTitle', { n: data.members.length }), invite: t('group.inviteTitle'),
      menus: t('group.menusManage') }[sheetName];
    const content = sheetName === 'more' ? [moreSection()]
      : sheetName === 'members' ? [membersSection()]
        : sheetName === 'invite' ? [inviteSection()]
          : [menusSection(), data.owner ? recommendSection() : null];
    const wasOpen = !sheet.hidden;
    sheet.replaceChildren(el('span', { class: 'grabber', 'aria-hidden': 'true' }),
      el('div', { class: 'block-head' }, el('h2', { class: 'h2 sheet-title', id: 'group-sheet-title', text: title }),
        el('button', { type: 'button', class: 'iconbtn', 'aria-label': t('close'), onclick: closeSheet }, icon('x'))),
      ...content.filter(Boolean));
    sheet.hidden = false; scrim.hidden = false;
    if (!wasOpen) sheet.querySelector('.block-head .iconbtn').focus({ preventScroll: true });
  }

  /** ⋯ 시트: 지금 서버가 지원하고 내 권한으로 할 수 있는 것만 (이름 변경·모임 삭제는 서버에 없어 넣지 않는다) */
  function moreSection() {
    const row = (label, ic, onclick, cls) => el('li', null, el('button', { type: 'button', class: 'row-link' + (cls ? ' ' + cls : ''), onclick },
      icon(ic), el('span', { class: 'grow', text: label })));
    const leave = async () => {
      if (!confirm(t('group.leaveConfirm'))) return;
      try { await Api.del(G + '/members/' + me); location.href = '/me/lists'; } catch (e) { status(e.message); }
    };
    return el('ul', { class: 'list action-list' },
      row(t('group.membersRow'), 'group', () => openSheet('members')),
      data.owner ? row(t('group.inviteTitle'), 'link', () => openSheet('invite')) : null,
      row(t('group.menusManage'), 'stack', () => openSheet('menus')),
      data.owner ? null : row(t('group.leave'), 'logout', leave, 'danger'));
  }

  /**
   * 노란 행동 영역: 설정 화면 없이 바로 대기실. 방 이름은 모임 이름으로 (기존 방 설정 API로 바꾼다).
   * 모임으로 만든 방이라 끝나면 모임 기록에 자동으로 남는다. 설정은 대기실에서 바꿀 수 있다.
   */
  async function newRoom(button) {
    button.disabled = true; // 중복 생성 방지
    try {
      const { data: room } = await Api.post('/api/rooms', { groupId: id });
      const title = [...t('group.roomTitle', { name: data.name })].slice(0, 40).join('');
      try {
        await Api.put('/api/rooms/' + encodeURIComponent(room.code) + '/settings',
          { title, groupId: id, stateVersion: room.stateVersion });
      } catch (e) { /* 이름을 못 바꿔도 방은 그대로 쓴다 */ }
      location.href = '/rooms/' + encodeURIComponent(room.code);
    } catch (e) { button.disabled = false; status(e.message); }
  }

  const RECENT = 5; // 상세에 보일 최근 기록 수
  const mode = () => (location.hash === '#records' ? 'list' : location.hash === '#calendar' ? 'calendar' : null);

  function render() {
    document.title = data.name;
    const body = $('group-body');
    if (mode()) { renderRecords(body); if (sheetName) renderSheet(); return; }
    $('group-back').setAttribute('href', '/me/lists');
    $('group-back').setAttribute('aria-label', t('group.back'));
    $('group-more').hidden = false;

    const head = el('section', { class: 'group-hero' },
      el('span', { class: 'group-icon xl', 'aria-hidden': 'true' }, icon('group')),
      el('div', { class: 'grow' }, el('h1', { class: 'group-name', text: data.name }),
        el('button', { type: 'button', class: 'linklike member-count', onclick: (e) => openSheet('members', e.currentTarget),
          text: t('group.memberCount', { n: data.members.length }) })));
    const faces = el('button', { type: 'button', class: 'member-faces', 'aria-label': t('group.membersTitle', { n: data.members.length }),
      onclick: (e) => openSheet('members', e.currentTarget) },
    ...data.members.slice(0, 5).map((m) => el('span', { class: 'avatar', 'aria-hidden': 'true',
      text: [...m.displayName][0] || '?' })),
    data.members.length > 5 ? el('span', { class: 'small muted', text: '+' + (data.members.length - 5) }) : null);
    const invite = data.owner ? el('button', { type: 'button', class: 'invite-chip', onclick: (e) => openSheet('invite', e.currentTarget) },
      el('span', { class: 'plus', 'aria-hidden': 'true' }, icon('plus')), el('span', { text: t('group.inviteTitle') })) : null;
    const people = el('div', { class: 'people-row' }, faces, invite);

    const cta = el('button', { type: 'button', class: 'cta-card' },
      el('span', { class: 'cta-title', text: t('group.ctaTitle') }),
      el('span', { class: 'cta-lead', text: t('group.ctaLead') }),
      el('span', { class: 'cta-go' }, el('span', { text: t('group.ctaGo') }), icon('arrow-right')));
    cta.addEventListener('click', () => newRoom(cta));

    body.replaceChildren(head, people, cta, recentSection());
    if (sheetName) renderSheet();
  }

  /** 함께한 메뉴: 최근 몇 개. 캘린더 아이콘·전체 보기는 #calendar·#records 로 */
  function recentSection() {
    const calendar = el('a', { class: 'iconbtn', href: '#calendar', 'aria-label': t('group.calendar'), title: t('group.calendar') }, icon('calendar'));
    const headRow = el('div', { class: 'block-head' }, el('h2', { class: 'h2', text: t('group.past') }), calendar);
    if (!data.history.length) {
      return el('section', { class: 'section' }, headRow,
        el('div', { class: 'empty' }, el('span', { class: 'empty-icon', 'aria-hidden': 'true' }, icon('fork')),
          el('p', { text: t('group.pastEmpty') })));
    }
    const box = el('div', { class: 'history' });
    HistoryView.mount(box, { records: records(), view: 'list', limit: RECENT, meta: peopleMeta });
    const all = data.history.length > RECENT
      ? el('a', { class: 'btn quiet block see-all', href: '#records', text: t('group.seeAll', { n: data.history.length }) }) : null;
    return el('section', { class: 'section' }, headRow, box, all);
  }

  /** 함께한 메뉴 전체: 목록(검색)·캘린더 전환. 뒤로 가기는 상세로 */
  function renderRecords(body) {
    $('group-back').setAttribute('href', '#');
    $('group-back').setAttribute('aria-label', t('group.backToGroup'));
    $('group-more').hidden = true;
    const tools = el('div', { class: 'tools' });
    const box = el('div', { class: 'history' });
    HistoryView.mount(box, { records: records(), view: mode(), toggleIn: tools, meta: peopleMeta });
    // 보기 전환은 주소에도 남긴다(뒤로 가기·새로 고침)
    tools.addEventListener('click', (e) => {
      const b = e.target.closest('button'); if (!b) return;
      const v = b.textContent === t('history.calendar') ? '#calendar' : '#records';
      if (location.hash !== v) history.replaceState(null, '', v);
    });
    body.replaceChildren(el('section', { class: 'section' },
      el('div', { class: 'block-head' }, el('h1', { class: 'h2', text: t('group.pastOf', { name: data.name }) }), tools), box));
  }

  const records = () => data.history.map((h) => ({ ...h, type: h.resultType, href: h.code ? '/rooms/' + encodeURIComponent(h.code) : null }));

  /** 그때 실제 참여한 회원 이니셜과 게스트 수 (명세 §11.3) */
  function peopleMeta(h) {
    const people = el('span', { class: 'people' }, el('span', { class: 'faces' }, ...h.people.slice(0, 4).map((n) =>
      el('span', { class: 'avatar sm', title: n, 'aria-label': n, text: [...n][0] || '?' }))));
    if (h.people.length > 4) people.append(el('span', { text: '+' + (h.people.length - 4) }));
    if (h.guests) people.append(el('span', { text: t('history.guests', { n: h.guests }) }));
    return people;
  }

  /** 모임 메뉴 20칸 (시트 안). 소유자는 칸마다 바꾸기와 CSV 교체 */
  function menusSection() {
    const list = el('ol', { class: 'menu-slots' });
    for (const m of data.menus) {
      const li = el('li', null, el('span', { class: 'pos', text: String(m.position) }),
        el('span', { class: 'grow' }, el('b', { text: name(m) }), el('span', { class: 'small muted', text: ' · ' + t('cat.' + m.category) })));
      if (data.owner) li.append(btn(t('group.replace'), () => replaceBox(li, m), 'small quiet'));
      list.append(li);
    }
    const section = el('section', { class: 'section' },
      el('p', { class: 'small muted', text: t(data.owner ? 'group.menusLead' : 'group.menusLeadMember') }), list);
    if (data.owner) section.append(csvBox());
    return section;
  }

  // 시안 C4: 고르기 칸 · 실패하면 '아무것도 바꾸지 않았다' 띠와 줄별 오류 · 성공 띠.
  // 성공하면 화면 전체를 다시 그리므로 결과는 csvNote에 두었다가 새 상자에 다시 보여 준다.
  let csvNote = null;
  function csvBox() {
    const file = el('input', { type: 'file', id: 'group-csv-file', class: 'file-input', accept: '.csv,text/csv', 'aria-describedby': 'group-csv-name' });
    const fileName = el('span', { class: 'small muted', id: 'group-csv-name', text: t('csv.noFile') });
    const result = el('div', { 'aria-live': 'polite' });
    const show = (note) => {
      csvNote = note;
      if (!note) { result.replaceChildren(); return; }
      result.replaceChildren(el('p', { class: 'banner ' + note.kind, text: note.text }));
      if (note.rows && note.rows.length) result.append(el('ul', { class: 'row-errors' }, ...note.rows.map((r) => el('li', null,
        el('span', { class: 'line', text: t('csv.line', r) }), el('span', { text: r.message })))));
    };
    const upload = btn(t('group.csvUpload'), async () => {
      show(null);
      if (!file.files.length) { show({ kind: 'error', text: t('csv.choose') }); return; }
      if (!confirm(t('group.csvConfirm'))) return;
      const form = new FormData(); form.append('file', file.files[0]);
      try {
        const response = await Api.post(G + '/menu-imports', form);
        csvNote = { kind: 'ok', text: t('group.csvDone') };
        data = response.data; render(); status(t('saved'));
      } catch (e) {
        show(e.rows && e.rows.length ? { kind: 'error', text: t('group.csvRejected', { n: e.rows.length }), rows: e.rows }
          : { kind: 'error', text: e.message || t('error') });
      }
    }, 'block');
    show(csvNote);
    upload.disabled = true;
    file.addEventListener('change', () => { const f = file.files[0]; fileName.textContent = f ? f.name : t('csv.noFile'); upload.disabled = !f; });
    return el('section', { class: 'csv-box' }, el('h3', { class: 'h3', text: t('group.csv') }),
      el('div', { class: 'file-pick' }, file,
        el('label', { for: 'group-csv-file', class: 'btn secondary small' }, el('b', { text: t('csv.file') })), fileName),
      el('details', { class: 'csv-help' }, el('summary', { class: 'small', text: t('csv.help') }),
        el('p', { class: 'small muted', text: t('group.csvHint') }),
        el('a', { class: 'small', href: '/samples/group-menus.csv', download: '', text: t('group.csvSample') })),
      upload, result);
  }

  /** 한 칸 바꾸기: 카탈로그 검색 → 선택하면 20개 전체를 PUT */
  function replaceBox(card, slot) {
    const input = el('input', { type: 'search', placeholder: t('group.replaceWith', { name: name(slot) }), 'aria-label': t('group.replaceWith', { name: name(slot) }) });
    const results = el('ul', { class: 'list results' });
    let timer;
    input.addEventListener('input', () => {
      clearTimeout(timer);
      timer = setTimeout(async () => {
        const q = input.value.trim();
        if (!q) { results.replaceChildren(); return; }
        const { data: items } = await Api.get('/api/menus?q=' + encodeURIComponent(q));
        const inList = new Set(data.menus.map((m) => m.menuId));
        results.replaceChildren(...items.filter((i) => !inList.has(i.id)).slice(0, 6).map((i) =>
          el('li', null, btn(name(i) + ' · ' + t('cat.' + i.category), () => {
            const ids = data.menus.map((m) => m.menuId);
            ids[slot.position - 1] = i.id;
            act(() => Api.put(G + '/menus', { menuIds: ids }), t('group.replaced'));
          }, 'link'))));
      }, 250);
    });
    card.replaceChildren(el('span', { class: 'pos', text: String(slot.position) }), el('div', { class: 'replace-box' }, input, results));
    input.focus();
  }

  function membersSection() {
    const list = el('ul', { class: 'list panel members' });
    for (const m of data.members) {
      const li = el('li', { class: 'member-row' }, el('span', { class: 'avatar', 'aria-hidden': 'true', text: [...m.displayName][0] || '?' }),
        el('span', { class: 'grow' }, el('b', { text: m.displayName }),
          m.owner ? el('span', { class: 'badge host', text: t('group.owner') }) : null));
      if (data.owner && !m.owner) {
        li.append(btn(t('group.kick'), () => {
          if (confirm(t('group.kickConfirm', { name: m.displayName }))) act(() => Api.del(G + '/members/' + m.userId));
        }, 'small quiet'));
      }
      if (!data.owner && String(m.userId) === String(me)) {
        li.append(btn(t('group.leave'), async () => {
          if (!confirm(t('group.leaveConfirm'))) return;
          try { await Api.del(G + '/members/' + me); location.href = '/me/lists'; } catch (e) { status(e.message); }
        }, 'small danger'));
      }
      list.append(li);
    }
    return el('section', { class: 'section' }, list);
  }

  /**
   * 친구 초대 (UX V4 §6): 모임 이름 · 짧은 안내 · [초대 링크 복사] · 24시간 안내. 링크 원문·남은 시간·재발급 버튼은 보이지 않는다.
   * 서버는 토큰 원문을 저장하지 않으므로, 이 브라우저에서 만든 아직 유효한 링크는 기억해 두었다가 다시 복사한다.
   * 없거나 만료됐으면 새로 만든다(서버에서 이전 링크는 무효가 되고, 이미 가입한 멤버는 그대로).
   */
  const INVITE_KEY = 'tmk-invite-' + id;
  function savedInvite() {
    try {
      const v = JSON.parse(localStorage.getItem(INVITE_KEY) || 'null');
      return v && v.path && Date.parse(v.expiresAt) - Date.now() > 60000 ? v : null; // 1분 남으면 새로
    } catch (e) { return null; }
  }
  function inviteSection() {
    const note = el('p', { class: 'small muted', 'aria-live': 'polite' });
    const fallback = el('div');
    const copy = el('button', { type: 'button', class: 'btn primary block' }, icon('link'), el('span', { text: t('group.inviteCopy') }));
    copy.addEventListener('click', async () => {
      copy.disabled = true; fallback.replaceChildren();
      let inv = savedInvite(), fresh = false;
      try {
        if (!inv) {
          const had = !!localStorage.getItem(INVITE_KEY);
          ({ data: inv } = await Api.post(G + '/invites'));
          fresh = had;
          try { localStorage.setItem(INVITE_KEY, JSON.stringify({ path: inv.path, expiresAt: inv.expiresAt })); } catch (e) { /* 저장 불가 */ }
        }
        const url = location.origin + inv.path;
        try {
          await navigator.clipboard.writeText(url);
          toast(fresh ? t('group.inviteCopiedNew') : t('group.inviteCopied'));
        } catch (e) { // 복사 권한이 없을 때만 링크를 보여 주고 직접 복사하게 한다
          const field = el('input', { type: 'text', readonly: true, value: url, 'aria-label': t('group.inviteTitle') });
          fallback.replaceChildren(field, el('p', { class: 'small muted', text: t('group.inviteCopyManual') }));
          field.select();
        }
      } catch (e) { note.textContent = e.message || t('error'); }
      copy.disabled = false;
    });
    return el('section', { class: 'section invite-sheet' },
      el('p', { class: 'invite-group' }, el('span', { class: 'group-icon', 'aria-hidden': 'true' }, icon('group')), el('b', { text: data.name })),
      el('p', { class: 'muted', text: t('group.inviteLead') }), copy, fallback,
      el('p', { class: 'small muted valid', text: t('group.inviteValid') }), note);
  }

  let toastTimer;
  function toast(text) {
    let box = document.getElementById('group-toast');
    if (!box) { box = el('p', { class: 'toast', id: 'group-toast', role: 'status' }); document.body.append(box); }
    box.replaceChildren(icon('check'), el('span', { text }));
    box.hidden = false;
    clearTimeout(toastTimer); toastTimer = setTimeout(() => { box.hidden = true; }, 2400);
  }

  function recommendSection() {
    const box = el('section', { class: 'section' }, el('h3', { class: 'h3', text: t('group.recommend') }),
      el('p', { class: 'muted small', text: t('group.recommendLead') }));
    if (!data.recommendations.length) box.append(el('p', { class: 'muted', text: t('group.recommendNone') }));
    for (const r of data.recommendations) {
      const select = el('select', { 'aria-label': t('group.recommendPosition') },
        ...data.menus.map((m) => el('option', { value: m.position, text: m.position + '. ' + name(m) })));
      box.append(el('div', { class: 'rec-row' }, el('b', { text: t('group.recommendItem', { name: name(r), n: r.rooms }) }),
        el('div', { class: 'join' }, select, btn(t('group.recommendApply'), () =>
          act(() => Api.post(G + '/recommendations', { key: r.key, position: Number(select.value) }), t('group.replaced')), 'secondary'))));
    }
    return box;
  }

  document.addEventListener('DOMContentLoaded', () => {
    $('group-more').setAttribute('aria-label', t('group.more'));
    $('group-more').addEventListener('click', (e) => { if (data) openSheet('more', e.currentTarget); });
    $('group-back').addEventListener('click', (e) => {
      if (!mode()) return; // 상세에서는 모임 목록으로
      e.preventDefault();
      history.pushState(null, '', location.pathname); render(); window.scrollTo(0, 0);
    });
    window.addEventListener('hashchange', () => { if (data) { render(); window.scrollTo(0, 0); } });
    $('group-scrim').addEventListener('click', closeSheet);
    document.addEventListener('keydown', (ev) => { if (ev.key === 'Escape' && sheetName) closeSheet(); });
    load();
  });
})();
