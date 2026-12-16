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

  /** 공통 아이콘 스프라이트 */
  function icon(name) {
    const NS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('class', 'icon'); svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS(NS, 'use'); use.setAttribute('href', '/img/icons.svg#' + name);
    svg.append(use);
    return svg;
  }

  const ymdFormat = new Intl.DateTimeFormat('en-CA', { timeZone: ZONE, year: 'numeric', month: '2-digit', day: '2-digit' });
  /** Instant ISO → 'yyyy-mm-dd' (KST) */
  const kstDay = (iso) => ymdFormat.format(new Date(iso));
  const dayText = (ymd) => new Intl.DateTimeFormat(EN ? 'en' : 'ko', { timeZone: 'UTC', month: 'long', day: 'numeric', weekday: 'short' })
    .format(new Date(ymd + 'T00:00:00Z'));
  const dayLong = (ymd) => new Intl.DateTimeFormat(EN ? 'en' : 'ko', { timeZone: 'UTC', month: 'long', day: 'numeric', weekday: 'long' })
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
   * @param opts   { records, view: 'calendar'|'list', storageKey(없으면 매번 view로 시작),
   *                 meta(record) → Node|null: 날짜 옆 작은 정보(모임 이름·참여자),
   *                 menu(record) → [{ label, icon, href?, download?, onclick? }]: 기록별 더보기(⋯) 시트,
   *                 limit: 목록에 보일 최근 개수(검색·전환 없이), toggleIn: 보기 전환을 넣을 곳(없으면 root 맨 위) }
   *               record = { closedAt, items[{name,nameEn,photoName}], href, type }
   */
  function mount(root, opts) {
    const records = [...opts.records].sort((a, b) => (b.closedAt || '').localeCompare(a.closedAt || ''));
    for (const r of records) r.day = r.closedAt ? kstDay(r.closedAt) : null;
    let view = opts.view;
    if (opts.storageKey) try { view = localStorage.getItem(opts.storageKey) || view; } catch (e) { /* 저장 불가 */ }
    const latest = records.find((r) => r.day);
    const today = kstDay(new Date().toISOString());
    let [year, month] = (latest ? latest.day : today).split('-').map(Number);
    month -= 1;
    let selected = latest ? latest.day : null;
    let query = '';

    // 시안 10: 캘린더/목록 전환은 제목 오른쪽의 작은 세그먼트
    const toggle = el('div', { class: 'seg view-toggle', role: 'group', 'aria-label': t('history.view') });
    const body = el('div', { class: 'history-body' });
    if (opts.limit) root.replaceChildren(body);
    else if (opts.toggleIn) { opts.toggleIn.replaceChildren(toggle); root.replaceChildren(body); }
    else root.replaceChildren(toggle, body);

    function setView(v) {
      view = v;
      if (opts.storageKey) try { localStorage.setItem(opts.storageKey, v); } catch (e) { /* 저장 불가 */ }
      render();
    }

    /** 기록 한 줄 (시안 10, UX V4 §5): 사진 · 메뉴 이름과 날짜 · 화살표. CSV·숨기기 같은 작업은 오른쪽 ⋯ 하나로 */
    function recordRow(r) {
      const label = recordLabel(r);
      const name = el('b', { class: label ? '' : 'muted', text: label || t('history.undecided') });
      const thumbs = el('span', { class: 'record-thumbs' + (r.items.length > 1 ? ' joint' : '') },
        ...(r.items.length ? r.items.slice(0, 2).map(tile) : [tile(null)]));
      const meta = el('span', { class: 'meta small muted' }, el('span', { text: r.day ? dayText(r.day) : '' }),
        r.type === 'PARTIAL_ACCEPTED' ? el('span', { class: 'badge', text: t('history.partial') }) : null,
        opts.meta ? opts.meta(r) : null);
      const inner = [thumbs, el('span', { class: 'record-main' }, name, meta), r.href ? el('span', { class: 'chev' }, icon('right')) : null];
      const main = r.href ? el('a', { class: 'record-link', href: r.href }, ...inner) : el('div', { class: 'record-link' }, ...inner);
      const items = opts.menu ? opts.menu(r) : [];
      const more = items.length ? el('button', { type: 'button', class: 'iconbtn record-more',
        'aria-label': t('history.moreFor', { name: label || t('history.undecided') }), 'aria-haspopup': 'dialog',
        onclick: (e) => openMenu(label || t('history.undecided'), items, e.currentTarget) }, icon('more')) : null;
      return el('li', { class: 'record' }, main, more);
    }

    /** 기록 더보기 시트. 화면에 하나만 만들어 두고 내용만 바꾼다(ui.js의 Sheet로 여닫는다). */
    function openMenu(title, items, from) {
      let sheet = document.getElementById('record-menu');
      if (!sheet) {
        const scrim = el('div', { class: 'scrim', 'data-for': 'record-menu', hidden: true });
        sheet = el('section', { class: 'sheet', id: 'record-menu', 'data-ui': true, role: 'dialog', 'aria-modal': 'true',
          'aria-labelledby': 'record-menu-title', hidden: true });
        document.body.append(scrim, sheet);
      }
      const close = () => window.Sheet.close(sheet);
      const list = el('ul', { class: 'list action-list' }, ...items.map((it) => el('li', null, it.href
        ? el('a', { class: 'row-link', href: it.href, download: it.download ? '' : null, onclick: close }, icon(it.icon), el('span', { class: 'grow', text: it.label }))
        : el('button', { type: 'button', class: 'row-link', onclick: () => { close(); it.onclick(); } }, icon(it.icon),
          el('span', { class: 'grow' }, el('span', { text: it.label }), it.hint ? el('span', { class: 'small muted hint', text: it.hint }) : null)))));
      sheet.replaceChildren(el('span', { class: 'grabber', 'aria-hidden': 'true' }),
        el('div', { class: 'block-head' }, el('h2', { id: 'record-menu-title', class: 'sheet-title', text: title }),
          el('button', { type: 'button', class: 'iconbtn', 'data-close': true, 'aria-label': t('close') }, icon('x'))), list);
      window.Sheet.open(sheet, from);
    }

    function renderList() {
      const search = el('input', { type: 'search', class: 'history-search', placeholder: t('history.search'),
        'aria-label': t('history.search'), value: query });
      const list = el('ul', { class: 'record-list' });
      const field = el('label', { class: 'field search' }, icon('search'), search);
      if (opts.limit) { // 최근 몇 개만: 검색·전환 없이 (모임 상세)
        list.replaceChildren(...records.slice(0, opts.limit).map(recordRow));
        body.replaceChildren(list);
        return;
      }
      const fill = () => {
        const q = query.trim().toLowerCase();
        const shown = records.filter((r) => !q || r.items.some((i) =>
          i.name.toLowerCase().includes(q) || (i.nameEn || '').toLowerCase().includes(q)));
        list.replaceChildren(...shown.map(recordRow));
        if (!shown.length) list.append(el('li', { class: 'muted', text: t(records.length ? 'history.noMatch' : 'history.empty') }));
      };
      search.addEventListener('input', () => { query = search.value; fill(); });
      fill();
      body.replaceChildren(field, list);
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
        if (joint) cell.append(el('span', { class: 'joint-mark' }, icon('chain')));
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
        el('button', { type: 'button', class: 'iconbtn', 'aria-label': t('history.prev'), onclick: () => shift(-1) }, icon('back')),
        el('h2', { class: 'h2', 'aria-live': 'polite', text: monthText(year, month) }),
        el('button', { type: 'button', class: 'iconbtn', 'aria-label': t('history.next'), onclick: () => shift(1) }, icon('right')));
      const grid = el('div', { class: 'calendar', role: 'grid' });
      const weekday = new Intl.DateTimeFormat(EN ? 'en' : 'ko', { timeZone: 'UTC', weekday: 'narrow' });
      for (let i = 0; i < 7; i++) grid.append(el('span', { class: 'weekday', text: weekday.format(new Date(Date.UTC(2023, 0, 1 + i))) }));
      // 그 달에 필요한 주만 (UX V4 §5). 첫 주 앞과 마지막 주 뒤의 앞뒤 달 날짜는 그대로 보여 준다
      const first = new Date(Date.UTC(year, month, 1));
      const start = new Date(first.getTime() - first.getUTCDay() * 86400000);
      const days = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
      const cells = Math.ceil((first.getUTCDay() + days) / 7) * 7;
      for (let i = 0; i < cells; i++) {
        const d = new Date(start.getTime() + i * 86400000);
        const ymd = d.getUTCFullYear() + '-' + pad(d.getUTCMonth() + 1) + '-' + pad(d.getUTCDate());
        grid.append(dayCell(ymd, d.getUTCDate(), d.getUTCMonth() === month));
      }
      const monthKey = year + '-' + pad(month + 1);
      const inMonth = records.some((r) => r.day && r.day.startsWith(monthKey));
      const detail = el('section', { class: 'day-detail', 'aria-live': 'polite' });
      const dayRecs = selected ? records.filter((r) => r.day === selected) : [];
      if (selected) detail.append(el('h2', { class: 'h2', text: dayLong(selected) }));
      if (dayRecs.length) detail.append(el('ul', { class: 'record-list' }, ...dayRecs.map(recordRow)));
      else detail.append(el('p', { class: 'muted', text: t(selected ? 'history.dayEmpty' : !records.length ? 'history.empty' : inMonth ? 'history.pickDay' : 'history.monthEmpty') }));
      // 범례는 이 달에 그 표시가 실제로 있을 때만, 날짜별 기록 아래 한 줄로
      const monthRecs = records.filter((r) => r.day && r.day.startsWith(monthKey));
      const days2 = new Set(), multi = monthRecs.some((r) => days2.size === days2.add(r.day).size);
      const joint = monthRecs.some((r) => r.items.length > 1);
      const legend = multi || joint ? el('p', { class: 'legend' },
        multi ? el('span', { class: 'count-demo', 'aria-hidden': 'true', text: '2' }) : null, multi ? el('span', { text: t('history.legendCount') }) : null,
        joint ? el('span', { class: 'link-demo', 'aria-hidden': 'true' }, icon('chain')) : null, joint ? el('span', { text: t('history.legendJoint') }) : null) : null;
      body.replaceChildren(...[el('section', { class: 'month' }, nav, grid), detail, legend].filter(Boolean));
    }

    function shift(delta) {
      month += delta;
      if (month < 0) { month = 11; year -= 1; }
      if (month > 11) { month = 0; year += 1; }
      selected = null;
      render();
    }

    function render() {
      const order = opts.view === 'list' ? ['list', 'calendar'] : ['calendar', 'list']; // 기본 보기가 앞 (시안 10·11)
      toggle.replaceChildren(...order.map((v) => el('button', {
        type: 'button', 'aria-pressed': view === v ? 'true' : 'false',
        text: t('history.' + v), onclick: () => setView(v) })));
      if (view === 'list') renderList(); else renderCalendar();
    }
    render();
  }

  window.HistoryView = { mount, kstDay, icon };
})();
