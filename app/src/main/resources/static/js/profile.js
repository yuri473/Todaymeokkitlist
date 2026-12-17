// 프로필 (UX V4 §7): 저장 알림은 잠깐 보이고 사라진다. 새로고침 때 다시 뜨지 않도록 주소의 ?saved도 지운다.
// 닉네임 시트의 저장 버튼은 값이 바뀌고 2–20자일 때만 쓸 수 있다. 최종 검증은 서버가 한다.
(function () {
  'use strict';
  const toast = document.querySelector('.toast');
  if (toast) {
    if (window.location.search.includes('saved')) history.replaceState(null, '', window.location.pathname);
    setTimeout(() => toast.remove(), 2500);
  }
  const input = document.getElementById('displayName'), save = document.getElementById('nickname-save');
  if (!input || !save) return;
  const length = (v) => [...v.trim()].length;
  const update = () => {
    const v = input.value;
    save.disabled = v.trim() === (input.dataset.current || '') || length(v) < 2 || length(v) > 20 || /[\r\n]/.test(v);
  };
  input.addEventListener('input', update);
  update();
})();
