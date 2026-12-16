// 내 기록: 기본 캘린더, 목록 전환·음식 검색·모임 연결·개인 CSV·개인 숨김 (명세 §11.4)
(function () {
  const root = document.getElementById('history');
  const status = document.getElementById('status');
  const say = (text, ...kids) => { status.replaceChildren(text, ...kids); };

  function link(href, text, cls) {
    const a = document.createElement('a');
    a.href = href; a.textContent = text; if (cls) a.className = cls;
    return a;
  }
  function button(text, onclick, cls) {
    const b = document.createElement('button');
    b.type = 'button'; b.className = 'btn small ' + (cls || ''); b.textContent = text;
    b.addEventListener('click', onclick);
    return b;
  }

  async function setHidden(code, hidden) {
    const url = '/api/me/rooms/' + encodeURIComponent(code) + '/hidden';
    await (hidden ? Api.put(url) : Api.del(url));
    await load();
  }

  async function load() {
    try {
      const { data } = await Api.get('/api/me/rooms');
      const records = data.past.map((p) => ({ ...p, href: '/rooms/' + encodeURIComponent(p.code), type: p.resultType }));
      HistoryView.mount(root, {
        records, view: 'calendar', storageKey: 'tmk-view-me',
        toggleIn: document.getElementById('history-toggle'),
        details: (r) => {
          if (!r.group) return null;
          // 모임 이름은 작은 표시로. 지금 회원이 아니면 이름만 (명세 §11.4)
          return r.group.member
            ? link('/groups/' + encodeURIComponent(r.group.id), r.group.name, 'badge group')
            : Object.assign(document.createElement('span'), { className: 'badge group', textContent: r.group.name });
        },
        // 보조 행동: 개인 CSV와 숨기기는 작은 아이콘 버튼 (이름은 읽어 준다)
        actions: (r) => {
          const csv = link('/api/me/rooms/' + encodeURIComponent(r.code) + '/result.csv', '', 'iconbtn');
          csv.setAttribute('download', '');
          csv.setAttribute('aria-label', t('csv.download'));
          csv.title = t('csv.download');
          csv.append(HistoryView.icon('download'));
          const hide = button('', async () => {
            if (!confirm(t('history.hideConfirm'))) return;
            try {
              await setHidden(r.code, true);
              say(t('history.hidden') + ' ', button(t('history.undo'), async () => {
                await setHidden(r.code, false); say(t('history.restored'));
              }, 'linklike'));
            } catch (e) { say(e.message); }
          }, 'iconbtn');
          hide.className = 'iconbtn';
          hide.setAttribute('aria-label', t('history.hide'));
          hide.title = t('history.hide');
          hide.append(HistoryView.icon('x'));
          return [csv, hide];
        },
      });
    } catch (e) { say(e.message || t('error')); }
  }
  load();
})();
