// 기록 목록·사진 캘린더 공통 화면 (명세 §11.4, U13). 내 기록과 모임 기록이 같은 데이터로 같은 모양을 쓴다.
// 날짜는 한국 시간(Asia/Seoul) 기준이다.
(function () {
  const EN = t('lang') === 'en';
  const ZONE = 'Asia/Seoul';
  const TILE_MAX = 4;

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

  const ymdFormat = new Intl.DateTimeFormat('en-CA', { timeZone: ZONE, year: 'numeric', month: '2-digit', day: '2-digit' });
  /** Instant ISO → 'yyyy-mm-dd' (KST) */
  const kstDay = (iso) => ymdFormat.format(new Date(iso));
  const dayText = (ymd) => new Intl.DateTimeFormat(EN ? 'en' : 'ko', { timeZone: 'UTC', month: 'long', day: 'numeric', weekday: 'short' })
    .format(new Date(ymd + 'T00:00:00Z'));
  const monthText = (y, m) => new Intl.DateTimeFormat(EN ? 'en' : 'ko', { timeZone: 'UTC', year: 'numeric', month: 'long' })
    .format(new Date(Date.UTC(y, m, 1)));
  const pad = (n) => String(n).padStart(2, '0');
  const itemName = (i) => (EN && i.nameEn) ? i.nameEn : i.name;
  /** 기록 한 줄 이름. 미결정이면 null. */
  const recordLabel = (r) => r.items.length ? r.items.map(itemName).join(' · ') : null;

  /** 음식 사진 한 칸. 사진이 없으면 음식 이모지와 접시 색(food-art.js). 미결정은 중립 식기. */
  function tile(item) {
    if (!item) return el('span', { class: 'tile neutral', 'aria-hidden': 'true', text: '🍽' });
    const box = FoodArt.decorate(el('span', { class: 'tile' }), item.photoName || itemName(item));
    if (item.photoName) {
      const img = el('img', { alt: '' }); // 불러온 뒤에 붙이므로 loading=lazy를 쓰지 않는다
      img.addEventListener('load', () => { box.textContent = ''; box.append(img); box.classList.add('photo'); });
      img.addEventListener('error', () => img.remove());
      img.src = '/images/menus/' + encodeURIComponent(item.photoName) + '.webp';
    }
    return box;
  }

  /**
   * @param root   그릴 곳
   * @param opts   { records, view: 'calendar'|'list', storageKey, actions(record) → Node[], details(record) → Node|null }
   *               record = { closedAt, items[{name,nameEn,photoName}], href, type }
   */
  function mount(root, opts) {
    const records = [...opts.records].sort((a, b) => (b.closedAt || '').localeCompare(a.closedAt || ''));
    for (const r of records) r.day = r.closedAt ? kstDay(r.closedAt) : null;
    let view = opts.view;
    try { view = localStorage.getItem(opts.storageKey) || view; } catch (e) { /* 저장 불가 */ }
    const latest = records.find((r) => r.day);
    const today = kstDay(new Date().toISOString());
    let [year, month] = (latest ? latest.day : today).split('-').map(Number);
    month -= 1;
    let selected = latest ? latest.day : null;
    let query = '';

    const toggle = el('div', { class: 'view-toggle', role: 'group', 'aria-label': t('history.view') });
    const body = el('div', { class: 'history-body' });
    root.replaceChildren(toggle, body);

    function setView(v) {
      view = v;
      try { localStorage.setItem(opts.storageKey, v); } catch (e) { /* 저장 불가 */ }
      render();
    }

    function recordRow(r) {
      const label = recordLabel(r);
      const name = el('strong', { class: label ? '' : 'muted', text: label || t('history.undecided') });
      const main = el('div', { class: 'record-main' },
        r.href ? el('a', { href: r.href }, name) : name,
        r.type === 'PARTIAL_ACCEPTED' ? el('span', { class: 'tag', text: t('history.partial') }) : null,
        el('div', { class: 'muted small', text: r.day ? dayText(r.day) : '' }),
        opts.details ? opts.details(r) : null);
      const thumbs = el('div', { class: 'record-thumbs' + (r.items.length > 1 ? ' joint' : '') },
        ...(r.items.length ? r.items.slice(0, 2).map(tile) : [tile(null)]));
      const actions = opts.actions ? opts.actions(r) : [];
      return el('li', { class: 'record' }, thumbs, main, actions.length ? el('div', { class: 'record-actions' }, ...actions) : null);
    }

    function renderList() {
      const search = el('input', { type: 'search', class: 'history-search', placeholder: t('history.search'),
        'aria-label': t('history.search'), value: query });
      const list = el('ul', { class: 'record-list' });
      const fill = () => {
        const q = query.trim().toLowerCase();
        const shown = records.filter((r) => !q || r.items.some((i) =>
          i.name.toLowerCase().includes(q) || (i.nameEn || '').toLowerCase().includes(q)));
        list.replaceChildren(...shown.map(recordRow));
        if (!shown.length) list.append(el('li', { class: 'muted', text: t(records.length ? 'history.noMatch' : 'history.empty') }));
      };
      search.addEventListener('input', () => { query = search.value; fill(); });
      fill();
      body.replaceChildren(search, list);
    }

    function dayCell(ymd, dayNumber, inMonth) {
      const recs = records.filter((r) => r.day === ymd);
      const cell = el('button', { type: 'button', class: 'day' + (inMonth ? '' : ' out') + (ymd === today ? ' today' : '')
        + (ymd === selected ? ' selected' : '') + (recs.length ? ' has' : ''), 'aria-pressed': ymd === selected ? 'true' : 'false' });
      cell.append(el('span', { class: 'day-number', text: String(dayNumber) }));
      if (recs.length) {
        // 기록 순서대로 사진(후보) 칸을 모은다. 미결정 기록은 식기 1칸.
        const tiles = [];
        let joint = false;
        for (const r of [...recs].reverse()) {
          if (!r.items.length) tiles.push(null);
          else { if (r.items.length > 1) joint = true; tiles.push(...r.items); }
        }
        const shown = tiles.slice(0, TILE_MAX);
        const tilesBox = el('span', { class: 'tiles n' + shown.length }, ...shown.map(tile));
        if (tiles.length > TILE_MAX) {
          tilesBox.lastChild.append(el('span', { class: 'more', text: t('history.more', { n: tiles.length - TILE_MAX + 1 }) }));
        }
        cell.append(tilesBox);
        if (recs.length > 1) cell.append(el('span', { class: 'count', text: String(recs.length) }));
        if (joint) cell.append(el('span', { class: 'joint-mark', text: '∞' }));
        const names = recs.map((r) => recordLabel(r) || t('history.undecided')).join(', ');
        cell.setAttribute('aria-label', dayText(ymd) + ' · ' + t('history.records', { n: recs.length }) + ' · ' + names);
      } else {
        cell.setAttribute('aria-label', dayText(ymd));
      }
      cell.addEventListener('click', () => { selected = ymd; render(); });
      return cell;
    }

    function renderCalendar() {
      const nav = el('div', { class: 'month-nav' },
        el('button', { type: 'button', class: 'btn small', 'aria-label': t('history.prev'), text: '‹', onclick: () => shift(-1) }),
        el('h3', { 'aria-live': 'polite', text: monthText(year, month) }),
        el('button', { type: 'button', class: 'btn small', 'aria-label': t('history.next'), text: '›', onclick: () => shift(1) }));
      const grid = el('div', { class: 'calendar', role: 'grid' });
      const weekday = new Intl.DateTimeFormat(EN ? 'en' : 'ko', { timeZone: 'UTC', weekday: 'narrow' });
      for (let i = 0; i < 7; i++) grid.append(el('span', { class: 'weekday', text: weekday.format(new Date(Date.UTC(2023, 0, 1 + i))) }));
      // 항상 6주(42칸): 달마다 높이가 바뀌지 않는다
      const first = new Date(Date.UTC(year, month, 1));
      const start = new Date(first.getTime() - first.getUTCDay() * 86400000);
      for (let i = 0; i < 42; i++) {
        const d = new Date(start.getTime() + i * 86400000);
        const ymd = d.getUTCFullYear() + '-' + pad(d.getUTCMonth() + 1) + '-' + pad(d.getUTCDate());
        grid.append(dayCell(ymd, d.getUTCDate(), d.getUTCMonth() === month));
      }
      const monthKey = year + '-' + pad(month + 1);
      const inMonth = records.some((r) => r.day && r.day.startsWith(monthKey));
      const detail = el('section', { class: 'day-detail', 'aria-live': 'polite' });
      const dayRecs = selected ? records.filter((r) => r.day === selected) : [];
      if (selected) detail.append(el('h3', { text: dayText(selected) }));
      if (dayRecs.length) detail.append(el('ul', { class: 'record-list' }, ...dayRecs.map(recordRow)));
      else detail.append(el('p', { class: 'muted', text: t(selected ? 'history.dayEmpty' : !records.length ? 'history.empty' : inMonth ? 'history.pickDay' : 'history.monthEmpty') }));
      body.replaceChildren(nav, grid, detail);
    }

    function shift(delta) {
      month += delta;
      if (month < 0) { month = 11; year -= 1; }
      if (month > 11) { month = 0; year += 1; }
      selected = null;
      render();
    }

    function render() {
      toggle.replaceChildren(...['calendar', 'list'].map((v) => el('button', {
        type: 'button', class: 'chip' + (view === v ? ' active' : ''), 'aria-pressed': view === v ? 'true' : 'false',
        text: t('history.' + v), onclick: () => setView(v) })));
      if (view === 'list') renderList(); else renderCalendar();
    }
    render();
  }

  window.HistoryView = { mount, kstDay };
})();
