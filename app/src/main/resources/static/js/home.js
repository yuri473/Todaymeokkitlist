// 홈: '이어서 하기' 목록
(function () {
  const list = document.getElementById('active-rooms');
  const empty = document.getElementById('active-empty');

  async function load() {
    try {
      const { data } = await Api.get('/api/rooms/active');
      list.replaceChildren();
      for (const room of data) {
        const li = document.createElement('li');
        const a = document.createElement('a');
        a.href = '/rooms/' + encodeURIComponent(room.code);
        a.textContent = room.title; // 사용자 입력은 textContent로만 출력
        const meta = document.createElement('span');
        meta.className = 'muted';
        meta.textContent = ' · ' + t('state.' + room.state) + (room.host ? ' · ' + t('host') : '');
        li.append(a, meta);
        list.append(li);
      }
      empty.hidden = data.length > 0;
    } catch (e) {
      empty.hidden = false;
    }
  }
  document.addEventListener('DOMContentLoaded', load);
})();
