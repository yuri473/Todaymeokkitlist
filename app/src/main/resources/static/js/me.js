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
        details: (r) => {
          if (!r.group) return null;
          // 모임 이름은 작게. 지금 회원이 아니면 이름만 (명세 §11.4)
          const g = r.group.member
            ? link('/groups/' + encodeURIComponent(r.group.id), r.group.name, 'tag group')
            : Object.assign(document.createElement('span'), { className: 'tag group', textContent: r.group.name });
          return g;
        },
        actions: (r) => [
          link('/api/me/rooms/' + encodeURIComponent(r.code) + '/result.csv', 'CSV', 'btn small'),
          button(t('history.hide'), async () => {
            if (!confirm(t('history.hideConfirm'))) return;
            try {
              await setHidden(r.code, true);
              say(t('history.hidden') + ' ', button(t('history.undo'), async () => {
                await setHidden(r.code, false); say(t('history.restored'));
              }, 'linklike'));
            } catch (e) { say(e.message); }
          }, 'ghost'),
        ],
      });
    } catch (e) { say(e.message || t('error')); }
  }
  load();
})();
