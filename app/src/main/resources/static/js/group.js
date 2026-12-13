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
    try { ({ data } = await Api.get(G)); render(); } catch (e) { status(e.message); $('actions').replaceChildren(btn(t('retry'), load, 'block')); }
  }
  async function act(fn, ok) {
    try { const r = await fn(); if (r && r.data && r.data.menus) { data = r.data; render(); } else await load(); status(ok || ''); }
    catch (e) { status(e.message || t('error')); }
  }

  function render() {
    const body = $('group-body');
    body.replaceChildren(menusSection(), historySection(), membersSection(), data.owner ? inviteSection() : null,
      data.owner ? recommendSection() : null);
    for (const node of [...body.childNodes]) if (node.nodeType === Node.TEXT_NODE && node.textContent === 'null') node.remove();
    $('actions').replaceChildren(btn(t('group.newRoom'), async () => {
      try {
        const { data: room } = await Api.post('/api/rooms', { groupId: id });
        location.href = '/rooms/' + encodeURIComponent(room.code);
      } catch (e) { status(e.message); }
    }, 'primary block'));
  }

  function menusSection() {
    const grid = el('div', { class: 'menu-grid' });
    for (const m of data.menus) {
      const card = el('div', { class: 'menu-card static' }, el('span', { text: m.position + '. ' + name(m) }),
        el('small', { class: 'muted', text: t('cat.' + m.category) }));
      if (data.owner) card.append(btn(t('group.replace'), () => replaceBox(card, m), 'small link'));
      grid.append(card);
    }
    const section = el('section', null, el('h2', { text: t('group.menus') }), grid);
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
    card.replaceChildren(input, results);
    input.focus();
  }

  // 공유 기록: 기본 목록, 캘린더 전환. 실제 참여 회원 이니셜과 게스트 수 (명세 §11.3, U13)
  function historySection() {
    const box = el('div', { class: 'history' });
    HistoryView.mount(box, {
      records: data.history.map((h) => ({ ...h, type: h.resultType, href: h.code ? '/rooms/' + encodeURIComponent(h.code) : null })),
      view: 'list', storageKey: 'tmk-view-group',
      details: (h) => {
        const people = el('div', { class: 'people' }, ...h.people.slice(0, 5).map((n) =>
          el('span', { class: 'avatar', title: n, 'aria-label': n, text: n.slice(0, 1) })));
        if (h.people.length > 5) people.append(el('span', { class: 'muted small', text: '+' + (h.people.length - 5) }));
        if (h.guests) people.append(el('span', { class: 'muted small', text: t('history.guests', { n: h.guests }) }));
        return people;
      },
    });
    return el('section', null, el('h2', { text: t('group.history') }), box);
  }

  function membersSection() {
    const list = el('ul', { class: 'list members' });
    for (const m of data.members) {
      const li = el('li', null, el('span', { class: 'name', text: m.displayName }),
        m.owner ? el('span', { class: 'tag host', text: t('group.owner') }) : null);
      if (data.owner && !m.owner) {
        li.append(btn(t('group.kick'), () => {
          if (confirm(t('group.kickConfirm', { name: m.displayName }))) act(() => Api.del(G + '/members/' + m.userId));
        }, 'small'));
      }
      if (!data.owner && m.userId === me) {
        li.append(btn(t('group.leave'), async () => {
          if (!confirm(t('group.leaveConfirm'))) return;
          try { await Api.del(G + '/members/' + me); location.href = '/me/lists'; } catch (e) { status(e.message); }
        }, 'small'));
      }
      list.append(li);
    }
    return el('section', null, el('h2', { text: t('group.members') }), list);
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
    return el('section', { class: 'card' }, el('h2', { text: t('group.invite') }), make, out);
  }

  function recommendSection() {
    const box = el('section', { class: 'card' }, el('h2', { text: t('group.recommend') }),
      el('p', { class: 'muted small', text: t('group.recommendLead') }));
    if (!data.recommendations.length) box.append(el('p', { class: 'muted', text: t('group.recommendNone') }));
    for (const r of data.recommendations) {
      const select = el('select', { 'aria-label': t('group.recommendPosition') },
        ...data.menus.map((m) => el('option', { value: m.position, text: m.position + '. ' + name(m) })));
      box.append(el('div', { class: 'row' }, el('span', { text: t('group.recommendItem', { name: name(r), n: r.rooms }) }),
        select, btn(t('group.recommendApply'), () =>
          act(() => Api.post(G + '/recommendations', { key: r.key, position: Number(select.value) }), t('group.replaced')), 'small')));
    }
    return box;
  }

  document.addEventListener('DOMContentLoaded', load);
})();
