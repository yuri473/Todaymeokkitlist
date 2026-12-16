// 화면 공통 하단 시트 (UX V4). 서버가 그린 시트를 여닫기만 한다.
//   <button data-sheet="이름">            → id가 '이름'인 .sheet를 연다
//   <section class="sheet" id="이름" data-open="true"> → 처음부터 열어 둔다(예: 서버 검증 오류로 돌아왔을 때)
//   시트 안의 [data-close], 바깥 어두운 면(.scrim[data-for=이름]), Esc 로 닫는다. 닫으면 연 버튼으로 초점을 돌려준다.
(function () {
  'use strict';
  let opener = null;

  function scrimFor(sheet) { return document.querySelector('.scrim[data-for="' + sheet.id + '"]'); }

  function open(sheet, from) {
    document.querySelectorAll('.sheet[data-ui]:not([hidden])').forEach((s) => { if (s !== sheet) close(s, false); });
    opener = from || document.activeElement;
    sheet.hidden = false;
    const scrim = scrimFor(sheet);
    if (scrim) scrim.hidden = false;
    const first = sheet.querySelector('[autofocus], input:not([type=hidden]):not([disabled]), button:not([disabled]), a[href]');
    if (first) first.focus({ preventScroll: true });
  }

  function close(sheet, restore = true) {
    sheet.hidden = true;
    const scrim = scrimFor(sheet);
    if (scrim) scrim.hidden = true;
    if (restore && opener && document.contains(opener)) opener.focus({ preventScroll: true });
    opener = null;
  }

  document.addEventListener('click', (e) => {
    const trigger = e.target.closest('[data-sheet]');
    if (trigger) {
      const sheet = document.getElementById(trigger.dataset.sheet);
      if (sheet) { e.preventDefault(); open(sheet, trigger); }
      return;
    }
    const closer = e.target.closest('.sheet[data-ui] [data-close]');
    if (closer) { close(closer.closest('.sheet')); return; }
    const scrim = e.target.closest('.scrim[data-for]');
    if (scrim) { const s = document.getElementById(scrim.dataset.for); if (s) close(s); }
  });

  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape') return;
    const openSheet = document.querySelector('.sheet[data-ui]:not([hidden])');
    if (openSheet) close(openSheet);
  });

  document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('.sheet[data-ui][data-open="true"]').forEach((s) => open(s, null));
  });

  window.Sheet = { open, close };
})();
