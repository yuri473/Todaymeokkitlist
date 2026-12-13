# 독립 메뉴 배틀 시안 (서비스 §12, UX U14, B_REFERENCE_GUIDE §5). python3 battle.py → battle.html
from _parts import *

def cheer(e, t, name, faces, me=False, cls=''):
    f = ''.join(f'<i class="{"me" if x == "나" else ""}">{x[0]}</i>' for x in faces)
    return (f'<button type="button" class="menu-card {cls}" aria-pressed="{str(me).lower()}">{photo(e, t)}'
            f'<span class="menu-name">{name}</span><span class="cheer-count"><span class="faces">{f}</span>{len(faces)}명 응원</span></button>')

entry = phone('B1 게임 탭: 메뉴 배틀 진입', topbar() + '''
<main class="container page-narrow">
  <div class="page-head"><p class="kicker">게임</p><h1>메뉴 배틀</h1>
  <p class="muted">고민 중인 메뉴를 하나씩 응원하고, 실력 게임으로 대결해요. 이긴 사람이 응원한 메뉴로 정해요.</p></div>
  <div class="home-tray" aria-hidden="true">''' + photo('🍔', 1) + photo('🍕', 5, 'stamped') + photo('🍗', 2) + photo('🌮', 3) + '''</div>
  <div class="stack-actions">
    <a class="btn primary block" href="#">배틀방 만들기</a>
    <form class="join"><input placeholder="초대 링크 또는 코드 입력" aria-label="초대 링크 또는 코드"><button class="btn" type="button">입장</button></form>
  </div>
  <p class="muted small">게임 결과는 내 기록이나 모임 기록에 남지 않아요.</p>
  <p class="note-b">게스트는 [배틀방 만들기] 뒤 닉네임만 입력, 회원은 바로 생성. 게임 목록·종목 미리보기·기록 불러오기 없음.</p>
</main>''', tabs='game')

lobby_body = topbar(False) + '''
<main class="container">
  <div class="page-head"><p class="kicker">배틀 대기실 · 4명</p><h1>민지님의 메뉴 배틀</h1></div>
  <section class="card invite-box">
    <button class="btn primary block" type="button">''' + icon('link') + '''초대 링크 복사</button>
    <details><summary>코드로 입장하기</summary><p class="invite-code">K4ZT 9QWE</p></details>
  </section>
  <section class="card">
    <div class="block-head"><h2>메뉴 후보</h2><span class="muted small">하나만 응원할 수 있어요</span></div>
    <div class="cheer-grid">''' + cheer('🍔', 1, '버거킹 와퍼', ['나', '준호'], me=True) + cheer('🍕', 5, '도미노 포테이토', ['수아']) \
    + cheer('🍗', 2, 'BBQ 황금올리브', ['지훈']) + '''
      <button type="button" class="add-card"><span class="menu-photo" aria-hidden="true">＋</span><span class="menu-name">다른 메뉴 추가하기</span></button>
    </div>
    <p class="note-b">모두 준비되면 버튼은 '시작하기', 미준비자가 있으면 B4 확인 창. 응원 0명인 후보는 숨김. 다른 카드를 누르면 내 응원이 옮겨짐(시작 전까지).</p>
  </section>
  <section class="card">
    <h2>참가자 준비</h2>
    <ul class="ready-list">
      <li><span class="avatar me">민</span><span class="name">민지 <span class="tag host">방장</span></span><span class="state-chip ready">응원 완료</span></li>
      <li><span class="avatar">준</span><span class="name">준호</span><span class="state-chip ready">응원 완료</span></li>
      <li><span class="avatar">수</span><span class="name">수아</span><span class="state-chip ready">응원 완료</span></li>
      <li><span class="avatar">지</span><span class="name">지훈</span><span class="state-chip ready">응원 완료</span></li>
      <li><span class="avatar">태</span><span class="name">태윤</span><span class="state-chip wait">고르는 중</span></li>
    </ul>
  </section>
  <div class="bottom-bar"><p class="small muted">4명 준비 · 1명 고르는 중</p>
    <button class="btn primary block" type="button">준비된 4명으로 시작하기</button></div>
</main>'''
lobby = phone('B2 배틀 대기실 (방장, 1명 미준비)', lobby_body)

sheet = phone('B3 다른 메뉴 추가 → 사진 고르기', lobby_body + '''
<div class="sheet-scrim"></div>
<section class="expand-panel sheet" role="dialog" aria-label="다른 메뉴 추가하기">
  <span class="grabber"></span><h3>어떤 메뉴를 응원할까요?</h3>
  <input type="search" value="맘스터치 싸이버거" aria-label="메뉴 이름">
  <p class="small muted">사진 고르기 (선택 사항)</p>
  <div class="photo-picker" role="radiogroup" aria-label="사진">
    <label><input type="radio" name="p" checked>''' + photo('🍔', 4) + '''</label>
    <label><input type="radio" name="p">''' + photo('🍔', 6) + '''</label>
    <label><input type="radio" name="p">''' + photo('🍟', 1) + '''</label>
    <label class="skip"><input type="radio" name="p"><span class="menu-photo">사진 없이</span></label>
  </div>
  <p class="photo-source">사진 출처 표시 자리 (공급자 확정 후)</p>
  <button class="btn primary block" type="button">추가하고 응원하기</button>
  <p class="note-b">검색 중: 사진 칸 skeleton · 실패/결과 없음: "사진을 찾지 못했어요. 사진 없이 추가할 수 있어요." 사진 상태와 관계없이 버튼은 항상 사용 가능.</p>
</section>''')

close = phone('B4 조기 마감 확인', lobby_body + '''
<div class="backdrop"></div>
<dialog class="confirm" open aria-labelledby="c1">
  <h2 id="c1">준비된 4명으로 시작할까요?</h2>
  <p class="muted">태윤님은 아직 응원을 고르지 않아서 이번 게임에 참여하지 않아요. 시작하면 응원을 바꿀 수 없어요.</p>
  <div class="dock-row"><button class="btn secondary" type="button">기다리기</button><button class="btn primary" type="button">시작하기</button></div>
</dialog>''')

reveal = phone('B5 종목 공개 (처음 공개, 탭 숨김)', topbar(False) + '''
<main class="container">
  <section class="game-stage">
    <p class="kicker">이번 종목</p>
    <h1 class="game-name">[종목 이름]</h1>
    <p class="game-rule">규칙 한두 줄. 예: 화면의 숫자가 5.00초가 되었다고 생각할 때 멈춤을 눌러요. 가장 가까운 사람이 이겨요.</p>
    <div class="my-cheer">''' + photo('🍔', 1) + '''<span><span class="small">내 응원</span><br><b>버거킹 와퍼</b></span></div>
    <button class="btn primary block" type="button">준비됐어요</button>
    <p class="small">준비 3/4 · 지훈님 기다리는 중</p>
  </section>
  <p class="note-b">종목은 서버가 '실제 구현된 종목' 중 균등 랜덤으로 1개 고름. 종목 목록·선택 UI 없음. 종목 수는 미정(결정 필요).</p>
</main>''')

play = phone('B6 플레이 → 제출 후 대기', topbar(False) + '''
<main class="container">
  <section class="game-stage">
    <p class="kicker">[종목 이름] · 남은 시간 18초</p>
    <div class="game-display" aria-live="off">3.41</div>
    <button class="btn primary block" type="button">멈춤</button>
  </section>
  <section class="card" style="margin-top:14px">
    <h2>다른 참가자</h2>
    <ul class="ready-list">
      <li><span class="avatar">준</span><span class="name">준호</span><span class="state-chip ready">제출</span></li>
      <li><span class="avatar">수</span><span class="name">수아</span><span class="state-chip wait">하는 중</span></li>
      <li><span class="avatar">지</span><span class="name">지훈</span><span class="state-chip off">연결 끊김</span></li>
    </ul>
  </section>
  <p class="note-b">제출 후에는 버튼 비활성 + "기록을 보냈어요. 다른 사람을 기다리는 중". 재접속 시 이 화면으로 복귀.</p>
</main>''')

def result(cap, head, body):
    return phone(cap, topbar(False) + '<main class="container"><section class="card">' + head + body + '''</section>
  <div class="bottom-bar"><div class="dock-row"><button class="btn secondary" type="button">홈으로</button><button class="btn primary" type="button">한 판 더</button></div></div></main>''')

win = result('B7 결과: 승리 메뉴', '''<div class="winner"><p class="muted">이긴 메뉴</p>''' + photo('🍔', 1) + '''<p class="final-menu">버거킹 와퍼</p>
  <p class="muted small">준호님이 0.03초 차이로 이겼어요</p></div>''', '''
  <h2 style="margin-top:18px">경기 결과</h2>
  <ol class="scoreboard">
    <li class="top"><span class="rank">1</span><span class="who"><b>준호</b><span class="small muted">버거킹 와퍼</span></span><span class="rec">0.03초</span></li>
    <li><span class="rank">2</span><span class="who"><b>수아</b><span class="small muted">도미노 포테이토</span></span><span class="rec">0.12초</span></li>
    <li><span class="rank">3</span><span class="who"><b>민지</b><span class="small muted">버거킹 와퍼</span></span><span class="rec">0.40초</span></li>
    <li class="none"><span class="rank">–</span><span class="who"><b>지훈</b><span class="small muted">BBQ 황금올리브</span></span><span class="rec">기록 없음</span></li>
  </ol>
  <p class="note-b">'합의'·'모두가 원한' 같은 표현 금지. 기록 없는 사람은 순위 없이 아래.</p>''')

same = result('B8 결과: 모두 같은 메뉴 (게임 생략)', '''<div class="winner"><p class="muted">모두 같은 메뉴를 응원했어요</p>''' + photo('🍕', 5) + '''<p class="final-menu">도미노 포테이토</p>
  <p class="muted small">그래서 게임 없이 정했어요</p></div>''', '')

rematch = phone('B9 공동 1등, 다른 메뉴 → 재대결', topbar(False) + '''
<main class="container">
  <section class="game-stage">
    <p class="kicker">재대결</p>
    <h1 class="game-name">공동 1등이 나왔어요</h1>
    <p class="game-rule">준호님(버거킹 와퍼)과 수아님(도미노 포테이토)이 같은 기록이에요. 두 사람만 한 번 더 겨뤄요.</p>
    <button class="btn primary block" type="button">재대결 시작</button>
    <p class="small">다른 참가자는 결과를 기다려요</p>
  </section>
  <p class="note-b">같은 메뉴를 응원한 공동 1등이면 재대결 없이 그 메뉴 승리. 재대결 종목·횟수 제한은 미정(결정 필요).</p>
</main>''')

norec = result('B10 결과: 유효 기록 없음', '''<div class="winner"><span class="error-plate" aria-hidden="true">🍽️</span>
  <p class="final-menu" style="font-size:1.5rem">이번 판은 승부가 나지 않았어요</p>
  <p class="muted small">아무도 기록을 내지 않았어요. 한 판 더 하거나 홈으로 갈 수 있어요.</p></div>''', '''
  <p class="note-b">무기록을 실력 승리로 표시하지 않음. 재시도 정책은 미정(결정 필요).</p>''')

open('battle.html', 'w').write(head('메뉴 배틀 시안') + entry + lobby + sheet + close + reveal + play + win + same + rematch + norec + '</body></html>')
print('battle.html')
