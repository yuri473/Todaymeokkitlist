// 내 기록 (명세 §11.4, UX V4 §5): 끝난 메뉴 결정만. 기본은 목록, 캘린더 전환·음식 검색.
// 기록별 ⋯: 결과 CSV 받기, 내 기록에서 숨기기(삭제 아님, 바로 되돌리기 가능). 진행 중인 방은 홈 '이어서 하기'에 있다.
(function () {
  const root = document.getElementById('history');
  const status = document.getElementById('status');
  const say = (text, ...kids) => { status.replaceChildren(text, ...kids); };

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

  async function hide(r) {
    if (!confirm(t('history.hideConfirm'))) return;
    try {
      await setHidden(r.code, true);
      say(t('history.hidden') + ' ', button(t('history.undo'), async () => {
        await setHidden(r.code, false); say(t('history.restored'));
      }, 'linklike'));
    } catch (e) { say(e.message); }
  }

  async function load() {
    try {
      const { data } = await Api.get('/api/me/rooms');
      const records = data.past.map((p) => ({ ...p, href: '/rooms/' + encodeURIComponent(p.code), type: p.resultType }));
      HistoryView.mount(root, {
        records, view: 'list',
        toggleIn: document.getElementById('history-toggle'),
        // 모임에서 정한 기록이면 모임 이름만 작게 (모임으로 가는 길은 모임 탭)
        meta: (r) => r.group ? Object.assign(document.createElement('span'), { className: 'badge group', textContent: r.group.name }) : null,
        menu: (r) => [
          { label: t('csv.download'), icon: 'download', href: '/api/me/rooms/' + encodeURIComponent(r.code) + '/result.csv', download: true },
          { label: t('history.hide'), hint: t('history.hideHint'), icon: 'eye-off', onclick: () => hide(r) },
        ],
      });
    } catch (e) { say(e.message || t('error')); }
  }
  load();
})();
