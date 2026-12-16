// 프로필 (시안 C3): 저장 알림은 잠깐 보이고 사라진다. 새로고침 때 다시 뜨지 않도록 주소의 ?saved도 지운다.
(function () {
  'use strict';
  const toast = document.querySelector('.toast');
  if (!toast) return;
  if (window.location.search.includes('saved')) history.replaceState(null, '', window.location.pathname);
  setTimeout(() => toast.remove(), 2500);
})();
