// 홈: '이어서 하기' 목록
(function () {
  const list = document.getElementById('active-rooms');
  const section = document.getElementById('continue-section');
  const error = document.getElementById('active-error');
  const retry = document.getElementById('active-retry');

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
      section.hidden = data.length === 0;
      error.hidden = true;
      retry.hidden = true;
    } catch (e) {
      section.hidden = false;
      error.hidden = false;
      retry.hidden = false;
    }
  }
  retry.addEventListener('click', load);
  document.addEventListener('DOMContentLoaded', load);
})();
