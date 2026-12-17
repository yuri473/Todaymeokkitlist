// 로그인·회원가입 (UX V4 §4): 비밀번호 보기/숨기기와 입력 중 비밀번호 확인 일치 안내.
// 서버 검증은 그대로다. 입력값·커서 위치·초점은 바꾸지 않고 type만 바꾼다.
(function () {
  'use strict';
  document.querySelectorAll('.pw-toggle').forEach((btn) => {
    const input = document.getElementById(btn.getAttribute('aria-controls'));
    const use = btn.querySelector('use');
    if (!input) return;
    btn.addEventListener('click', () => {
      const show = input.type === 'password';
      const start = input.selectionStart, end = input.selectionEnd;
      input.type = show ? 'text' : 'password';
      btn.setAttribute('aria-pressed', String(show));
      btn.setAttribute('aria-label', show ? btn.dataset.hide : btn.dataset.show);
      if (use) use.setAttribute('href', use.getAttribute('href').replace(/#.*$/, show ? '#eye-off' : '#eye'));
      if (document.activeElement === input && start !== null) input.setSelectionRange(start, end);
    });
    // 보낼 때는 다시 가린다(자동 완성·화면 기록에 평문이 남지 않게)
    if (input.form) input.form.addEventListener('submit', () => { input.type = 'password'; });
  });

  const pw = document.getElementById('password'), confirm = document.getElementById('passwordConfirm');
  const note = document.getElementById('passwordConfirm-match');
  if (!pw || !confirm || !note) return;
  function update() {
    if (!confirm.value) { note.textContent = ''; note.className = 'field-hint match'; return; }
    const same = confirm.value === pw.value;
    note.textContent = same ? note.dataset.match : note.dataset.mismatch;
    note.className = 'field-hint match ' + (same ? 'ok' : 'no');
  }
  confirm.addEventListener('input', update);
  pw.addEventListener('input', () => { if (confirm.value) update(); });
})();
