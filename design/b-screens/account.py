# 인증·계정·CSV·오류 시안. python3 account.py → account.html
from _parts import *

login = phone('C1 로그인 (오류)', topbar() + '''
<main class="container page-narrow">
  <div class="page-head"><h1>로그인</h1><p class="muted">내 기록과 모임을 쓰려면 로그인해 주세요.</p></div>
  <p class="banner error" role="alert">아이디 또는 비밀번호가 맞지 않아요.</p>
  <form class="auth-card">
    <label for="u">아이디</label><input id="u" value="minji" autocomplete="username">
    <label for="p">비밀번호</label><input id="p" type="password" value="xxxxxxxx" aria-invalid="true" aria-describedby="pe">
    <p class="field-error" id="pe">비밀번호를 다시 확인해 주세요.</p>
    <button class="btn primary block" type="button" style="margin-top:16px">로그인</button>
  </form>
  <p class="auth-switch">아직 계정이 없나요? <a href="#">회원가입</a></p>
  <p class="note-b">로그인 후 원래 가려던 곳(내 기록·모임·초대)으로 돌아감. 5회 실패 잠금 안내는 같은 banner.error.</p>
</main>''', tabs='profile')

signup = phone('C2 회원가입 (항목별 오류)', topbar() + '''
<main class="container page-narrow">
  <div class="page-head"><h1>회원가입</h1></div>
  <form class="auth-card">
    <label for="su">아이디</label><input id="su" value="mj" aria-invalid="true" aria-describedby="sue">
    <p class="field-error" id="sue">아이디는 4~24자의 영문 소문자·숫자로 만들어 주세요.</p>
    <label for="sn">닉네임</label><input id="sn" value="민지"><p class="field-hint">방에서 다른 사람에게 보이는 이름이에요.</p>
    <label for="sp">비밀번호</label><input id="sp" type="password" value="xxxxxxxxxx"><p class="field-hint">8자 이상</p>
    <label for="sc">비밀번호 확인</label><input id="sc" type="password" value="xxxxxxx" aria-invalid="true" aria-describedby="sce">
    <p class="field-error" id="sce">비밀번호가 서로 달라요.</p>
    <button class="btn primary block" type="button" style="margin-top:16px">가입하기</button>
  </form>
  <p class="auth-switch">이미 계정이 있나요? <a href="#">로그인</a></p>
</main>''', tabs='profile')

account = phone('C3 계정 설정 (회원, B 구현)', topbar() + '''
<main class="container page-narrow">
  <h1>프로필</h1>
  <section class="card profile-card"><span class="avatar lg me" aria-hidden="true">민</span><div class="grow"><h2>민지</h2><p class="muted small">minji</p></div></section>
  <form class="auth-card">
    <label for="nn">닉네임</label><input id="nn" value="민지"><p class="field-hint">새로 만드는 방부터 이 이름이 쓰여요.</p>
    <button class="btn primary block" type="button" style="margin-top:12px">저장</button>
  </form>
  <section class="card"><ul class="list menu-list">
    <li><a class="row-link" href="#"><span>언어</span><span class="muted">English</span></a></li>
    <li><a class="row-link" href="#"><span>내 메뉴 목록</span><span class="chev">›</span></a></li></ul></section>
  <button class="btn block" type="button">로그아웃</button>
  <p class="note-b">현재 제품 /profile 셸(A)에 닉네임 저장 폼만 B가 추가. 계정 삭제 등 확인되지 않은 기능은 넣지 않음(U14).</p>
</main>
<p class="toast" role="status">''' + icon('check') + '''닉네임을 저장했어요</p>''', tabs='profile')

csv = phone('C4 CSV 올리기 (방 설정)', topbar(False) + '''
<main class="container">
  <section class="card">
    <h2>메뉴 CSV 올리기</h2>
    <p class="muted small">이름,분류 두 열로 된 파일을 올리면 이 방의 메뉴에 더해져요. <a href="#">예시 파일 받기</a></p>
    <label class="upload-box">''' + icon('download') + '''<b>CSV 파일 고르기</b><span class="small">최대 200줄 · UTF-8</span><input type="file" class="sr-only"></label>
    <p class="banner error" role="alert">3줄을 읽지 못해서 아무것도 올리지 않았어요. 고친 뒤 다시 올려 주세요.</p>
    <ul class="row-errors">
      <li><span class="line">4줄</span><span>분류 'DESSERT'는 쓸 수 없어요</span></li>
      <li><span class="line">9줄</span><span>메뉴 이름이 비어 있어요</span></li>
      <li><span class="line">12줄</span><span>메뉴 이름이 40자를 넘어요</span></li>
    </ul>
  </section>
  <section class="card">
    <p class="banner ok" role="status">메뉴 12개를 더했어요.</p>
    <ul class="list"><li>부대찌개 <span class="tag">한식</span></li><li>마라샹궈 <span class="tag">중식</span></li></ul>
  </section>
  <p class="note-b">실패 시 전체 롤백(서비스 §15). 결과 CSV 내려받기는 결과 화면 아래 보조 링크(A 적용).</p>
</main>''')

def err(cap, emoji, title, desc, actions, code='', tabs=None):
    return phone(cap, topbar() + f'''
<main class="container"><section class="error-page"><span class="error-plate" aria-hidden="true">{emoji}</span>
  <h1>{title}</h1><p class="muted">{desc}</p><div class="stack-actions">{actions}</div>
  {f'<p class="code">{code}</p>' if code else ''}</section></main>''', tabs=tabs)

e404 = err('E1 없는 페이지 (404)', '🍽️', '찾는 페이지가 없어요', '주소가 바뀌었거나 지워졌어요.', '<a class="btn primary block" href="#">홈으로</a>', '요청 번호 7f3a-21c9', tabs='home')
e403 = err('E2 권한 없음 (403)', '🔒', '이 모임의 회원만 볼 수 있어요', '초대 링크로 가입한 뒤 다시 열어 주세요.', '<a class="btn primary block" href="#">홈으로</a><a class="btn block" href="#">다른 계정으로 로그인</a>', tabs='group')
efull = err('E3 방 입장 불가 (시작됨·종료·만석)', '🚪', '이미 시작한 방이에요', '시작한 뒤에는 새로 들어갈 수 없어요. 이 방에 있던 사람은 같은 기기에서 다시 들어올 수 있어요.', '<a class="btn primary block" href="#">새 방 만들기</a><a class="btn block" href="#">홈으로</a>')
e500 = err('E4 서버 오류 (500)', '🥄', '잠깐 문제가 생겼어요', '잠시 뒤 다시 시도해 주세요. 계속되면 아래 요청 번호를 알려 주세요.', '<button class="btn primary block" type="button">다시 시도</button><a class="btn block" href="#">홈으로</a>', '요청 번호 c41d-90ab')
offline = phone('E5 연결 끊김 (방 안 배너)', topbar(False) + '''
<main class="container"><p class="banner error" role="alert"><b>연결이 끊겼어요.</b> 다시 연결하는 중이에요. 고른 내용은 그대로 있어요.</p>
<section class="card"><h2>별로인 메뉴가 있나요?</h2><div class="menu-grid">''' + ''.join(f'<button class="menu-card" aria-pressed="false">{photo(e,t)}<span class="menu-name">{n}</span></button>' for e,t,n in [('🍲',2,'김치찌개'),('🍜',5,'짬뽕'),('🍣',4,'초밥')]) + '''</div></section></main>''')

open('account.html', 'w').write(head('인증·계정·CSV·오류 시안') + login + signup + account + csv + e404 + e403 + efull + e500 + offline + '</body></html>')
print('account.html')
