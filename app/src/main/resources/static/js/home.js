// 홈: '이어서 하기' → '최근 이용한 모임' (UX U03). 사용자 입력은 textContent로만 출력한다.
(function () {
  const root = document.getElementById('home');
  const list = document.getElementById('active-rooms');
  const section = document.getElementById('continue-section');
  const error = document.getElementById('active-error');
  const retry = document.getElementById('active-retry');
  const recentSection = document.getElementById('recent-section');
  const recentList = document.getElementById('recent-groups');

  function node(tag, cls, text) {
    const e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text != null) e.textContent = text;
    return e;
  }

  function chev() {
    const NS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('class', 'icon chev'); svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS(NS, 'use'); use.setAttribute('href', '/img/icons.svg#right');
    svg.append(use);
    return svg;
  }

  // 이어서 하기 한 줄: 방 이름과 현재 단계, 오른쪽 화살표
  function roomRow(room) {
    const li = document.createElement('li');
    const a = node('a', 'panel resume');
    a.href = '/rooms/' + encodeURIComponent(room.code);
    const body = node('span', 'grow');
    body.append(node('b', null, room.title),
      node('span', 'small muted', t('state.' + room.state) + (room.host ? ' · ' + t('host') : '')));
    a.append(FoodArt.decorate(node('span', 'menu-photo thumb'), room.title), body, chev());
    li.append(a);
    return li;
  }

  // 최근 모임 한 줄: 본체는 모임 상세, 버튼은 그 모임으로 바로 방 만들기
  function groupRow(g) {
    const li = document.createElement('li');
    const row = node('div', 'panel group-row');
    const a = node('a', 'grow');
    a.href = '/groups/' + encodeURIComponent(g.id);
    a.append(node('b', null, g.name), node('span', 'small muted', t('home.members', { n: g.memberCount })));
    const go = node('button', 'btn primary small', t('home.start'));
    go.type = 'button';
    go.setAttribute('aria-label', t('home.startLabel', { name: g.name }));
    go.addEventListener('click', async () => {
      go.disabled = true; // 중복 생성 방지
      try {
        const { data } = await Api.post('/api/rooms', { groupId: g.id });
        location.href = '/rooms/' + encodeURIComponent(data.code);
      } catch (e) {
        go.disabled = false;
        error.textContent = t('home.startError');
        error.hidden = false;
      }
    });
    row.append(a, go);
    li.append(row);
    return li;
  }

  async function loadRecent(activeCount) {
    if (root.dataset.account !== 'true') return;
    try {
      const { data } = await Api.get('/api/groups');
      const shown = data.slice(0, activeCount ? 1 : 2); // 복귀 영역이 있으면 1개, 없으면 2개
      recentList.replaceChildren(...shown.map(groupRow));
      recentSection.hidden = shown.length === 0;
    } catch (e) {
      recentSection.hidden = true; // 부가 영역이므로 실패해도 진입 CTA를 막지 않는다
    }
  }

  async function load() {
    let count = 0;
    try {
      const { data } = await Api.get('/api/rooms/active');
      count = data.length;
      list.replaceChildren(...data.map(roomRow));
      section.hidden = data.length === 0;
      error.hidden = true;
      retry.hidden = true;
    } catch (e) {
      section.hidden = false;
      error.hidden = false;
      retry.hidden = false;
    }
    await loadRecent(count);
  }
  retry.addEventListener('click', load);
  document.addEventListener('DOMContentLoaded', load);
})();
