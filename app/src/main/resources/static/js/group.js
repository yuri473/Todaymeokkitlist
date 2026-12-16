// 메뉴 목록(모임) 화면: 20개 메뉴, 새 방, 날짜별 최종 메뉴, 멤버, 초대, 교체 추천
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

  // 하단 시트 하나를 메뉴 목록·초대·모임 관리가 같이 쓴다. 열린 시트는 다시 그려도 유지한다.
  let sheetName = null;
  function openSheet(which) { sheetName = which; renderSheet(); }
  function closeSheet() { sheetName = null; renderSheet(); }
  function renderSheet() {
    const sheet = $('group-sheet');
    const scrim = $('group-scrim');
    if (!sheetName) { sheet.hidden = true; scrim.hidden = true; sheet.replaceChildren(); return; }
    const title = { menus: t('group.menusRow', { n: data.menus.length }), invite: t('group.invite'), manage: t('group.manage') }[sheetName];
    const content = sheetName === 'menus' ? [menusSection()]
      : sheetName === 'invite' ? [inviteSection()]
        : [membersSection(), data.owner ? recommendSection() : null];
    const wasOpen = !sheet.hidden;
    sheet.replaceChildren(el('span', { class: 'grabber', 'aria-hidden': 'true' }),
      el('div', { class: 'block-head' }, el('h2', { class: 'h2', id: 'group-sheet-title', text: title }),
        el('button', { type: 'button', class: 'iconbtn', 'aria-label': t('close'), onclick: closeSheet }, icon('x'))),
      ...content.filter(Boolean));
    sheet.hidden = false; scrim.hidden = false;
    if (!wasOpen) sheet.querySelector('.block-head .iconbtn').focus({ preventScroll: true });
  }

  async function newRoom(button) {
    button.disabled = true; // 중복 생성 방지
    try {
      const { data: room } = await Api.post('/api/rooms', { groupId: id });
      location.href = '/rooms/' + encodeURIComponent(room.code);
    } catch (e) { button.disabled = false; status(e.message); }
  }

  /** 시안 11: 이름 · 회원 얼굴과 요약 · [메뉴 정하기][+초대] → 모임 메뉴 줄 → 지난 결정 */
  function render() {
    const body = $('group-body');
    const faces = el('span', { class: 'faces', 'aria-hidden': 'true' }, ...data.members.slice(0, 5).map((m) =>
      el('span', { class: 'avatar' + (String(m.userId) === String(me) ? ' me' : ''), text: [...m.displayName][0] || '?' })));
    const start = btn(t('group.start'), () => newRoom(start), 'primary');
    const invite = data.owner ? el('button', { type: 'button', class: 'btn secondary', onclick: () => openSheet('invite') },
      icon('plus'), el('span', { text: t('group.inviteShort') })) : null;
    const head = el('section', { class: 'group-head' },
      el('h1', { class: 'h1', text: data.name || $('group-name').textContent }),
      el('div', { class: 'members-line' }, faces,
        el('span', { class: 'small muted', text: t('group.summary', { n: data.members.length, m: data.history.length }) })),
      el('div', { class: 'dock-row' }, start, invite));
    const menus = el('button', { type: 'button', class: 'panel menus-row', onclick: () => openSheet('menus') },
      el('span', { class: 'grow' }, el('b', { text: t('group.menusRow', { n: data.menus.length }) }),
        el('span', { class: 'small muted', text: t('group.menusHint') })), el('span', { class: 'chev' }, icon('right')));
    body.replaceChildren(head, menus, historySection());
    if (sheetName) renderSheet();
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
    const section = el('section', { class: 'section' }, list);
    if (data.owner) section.append(csvBox());
    return section;
  }

  // 시안 C4: 고르기 칸 · 실패하면 '아무것도 바꾸지 않았다' 띠와 줄별 오류 · 성공 띠.
  // 성공하면 화면 전체를 다시 그리므로 결과는 csvNote에 두었다가 새 상자에 다시 보여 준다.
  let csvNote = null;
  function csvBox() {
    const file = el('input', { type: 'file', id: 'group-csv-file', accept: '.csv,text/csv' });
    const result = el('div', { 'aria-live': 'polite' });
    const show = (note) => {
      csvNote = note;
      if (!note) { result.replaceChildren(); return; }
      result.replaceChildren(el('p', { class: 'banner ' + note.kind, text: note.text }));
      if (note.rows && note.rows.length) result.append(el('ul', { class: 'row-errors' }, ...note.rows.map((r) => el('li', null,
        el('span', { class: 'line', text: t('csv.line', r) }), el('span', { text: r.message })))));
    };
    const upload = btn(t('group.csv'), async () => {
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
    return el('div', { class: 'card stack' },
      el('div', { class: 'upload-box' },
        el('label', { for: 'group-csv-file' }, el('b', { text: t('csv.file') })), file,
        el('p', { class: 'small', text: t('group.csvHint') }),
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

  // 공유 기록: 기본 목록, 캘린더 전환. 실제 참여 회원 이니셜과 게스트 수 (명세 §11.3, U13)
  function historySection() {
    const box = el('div', { class: 'history' });
    const tools = el('div', { class: 'tools' });
    HistoryView.mount(box, {
      toggleIn: tools,
      records: data.history.map((h) => ({ ...h, type: h.resultType, href: h.code ? '/rooms/' + encodeURIComponent(h.code) : null })),
      view: 'list', storageKey: 'tmk-view-group',
      details: (h) => {
        const people = el('div', { class: 'people' }, el('span', { class: 'faces' }, ...h.people.slice(0, 5).map((n) =>
          el('span', { class: 'avatar sm', title: n, 'aria-label': n, text: [...n][0] || '?' }))));
        if (h.people.length > 5) people.append(el('span', { class: 'muted small', text: '+' + (h.people.length - 5) }));
        if (h.guests) people.append(el('span', { class: 'muted small', text: t('history.guests', { n: h.guests }) }));
        return people;
      },
    });
    return el('section', { class: 'section' }, el('div', { class: 'block-head' }, el('h2', { class: 'h2', text: t('group.past') }), tools), box);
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
    return el('section', { class: 'section' }, el('h3', { class: 'h3', text: t('group.members') }), list);
  }

  function inviteSection() {
    const out = el('div');
    const make = btn(t('group.inviteMake'), async () => {
      try {
        const { data: inv } = await Api.post(G + '/invites');
        const url = location.origin + inv.path;
        const field = el('input', { type: 'text', readonly: true, value: url, 'aria-label': t('group.invite') });
        out.replaceChildren(field, btn(t('copyLink'), async () => {
          try { await navigator.clipboard.writeText(url); status(t('copied')); } catch (e) { field.select(); status(t('copyFailed')); }
        }, 'small'), el('p', { class: 'muted small', text: t('group.inviteHint') }));
        make.textContent = t('group.inviteRotate');
      } catch (e) { status(e.message); }
    });
    make.classList.add('primary', 'block');
    return el('section', { class: 'section' }, make, out);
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
    $('group-back').setAttribute('aria-label', t('group.back'));
    $('group-manage').setAttribute('aria-label', t('group.manage'));
    $('group-manage').addEventListener('click', () => { if (data) openSheet('manage'); });
    $('group-scrim').addEventListener('click', closeSheet);
    document.addEventListener('keydown', (ev) => { if (ev.key === 'Escape' && sheetName) closeSheet(); });
    load();
  });
})();
