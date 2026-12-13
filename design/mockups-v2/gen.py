"""메뉴 제안·불호·꼭 빼기·결과 시안 본문 생성 (같은 카드 마크업을 쓰도록 한곳에서 만든다)."""
CHECK = '<i class="sticker" aria-hidden="true"><svg class="icon"><use href="icons.svg#check"/></svg></i>'
def img(n): return f'<img src="photos/{n}.jpg" alt="">'
def food(n, state="", kinds=None, hint=None, extra=""):
    inner = img(n) + {"picked": CHECK, "own": '<span class="own-tag">내 메뉴</span>', "meh": '<span class="meh-band">별로</span>',
                      "vetoed": '<i class="stamp" aria-hidden="true"></i>'}.get(state, "")
    photo = f'<span class="photo">{inner}</span>'
    if kinds: photo = f'<span class="stack">{photo}</span>'
    h = hint or (f'<span class="hint"><svg class="icon"><use href="icons.svg#stack"/></svg>{kinds}</span>' if kinds else "")
    if hint: h = f'<span class="hint">{hint}</span>'
    pressed = {"picked": 'aria-pressed="true"', "meh": 'aria-pressed="true"', "vetoed": 'aria-pressed="true"', "own": 'aria-disabled="true"'}.get(state, 'aria-pressed="false"')
    cls = " ".join(x for x in ["food", "family" if kinds else "", state] if x)
    return f'<button class="{cls}" {pressed}{extra}>{photo}<span class="name">{n}</span>{h}</button>'
def bar(label, right, steps):
    spans = "".join(f'<span class="{s}"></span>' for s in steps)
    return f'''<header class="appbar"><button class="iconbtn" aria-label="나가기"><svg class="icon"><use href="icons.svg#back"/></svg></button>
    <span class="name">저녁팟</span><span class="count-people"><svg class="icon"><use href="icons.svg#person"/></svg>4</span></header>
  <div class="progress"><div class="bars" aria-hidden="true">{spans}</div><div class="label"><b>{label}</b><span>{right}</span></div></div>'''
X = '<svg class="icon"><use href="icons.svg#x"/></svg>'

# 메뉴 제안
grid = [food("김치찌개","picked"), food("돼지국밥"), food("냉면","picked",kinds="종류 3",hint="물냉면 고름"), food("제육볶음"), food("비빔밥",kinds="종류 4"),
        food("칼국수"), food("삼겹살"), food("떡갈비"), food("순두부찌개"), food("보쌈"), food("갈비탕"), food("닭볶음탕",kinds="종류 2")]
open("src/02-suggest.html","w").write(f'''<!-- title:메뉴 제안 v2 — 모임 방, 2개 고름 -->
<div class="app">
  {bar("메뉴 고르기","4명 중 1명 제출",["now","",""])}
  <main class="page">
    <section class="intro">
      <h1 class="title-l">오늘 뭐 먹을까요?</h1>
      <p class="sub">먹고 싶은 메뉴를 3개까지 골라 주세요.</p>
      <label class="field"><svg class="icon"><use href="icons.svg#search"/></svg><input type="search" placeholder="메뉴 이름으로 찾기" aria-label="메뉴 이름으로 찾기"></label>
    </section>
    <section class="recent">
      <h2 class="title-m">지난번 선택했던 메뉴</h2>
      <div class="grid3">{food("치즈돈가스")}{food("마라탕")}{food("육회비빔밥")}</div>
    </section>
    <section class="menu">
      <div class="tabs" role="tablist" aria-label="메뉴 분류">
        <button class="tab" role="tab" aria-selected="true">한식 <span class="n">2</span></button><button class="tab" role="tab">중식</button><button class="tab" role="tab">일식</button>
        <button class="tab" role="tab">양식</button><button class="tab" role="tab">분식</button><button class="tab" role="tab">치킨·버거</button><button class="tab" role="tab">기타</button>
      </div>
      <div class="grid3">{"".join(grid)}</div>
    </section>
    <div class="dock">
      <div class="picks" aria-label="내가 고른 메뉴">
        <span class="pick">김치찌개<button aria-label="김치찌개 해제">{X}</button></span>
        <span class="pick">물냉면<button aria-label="물냉면 해제">{X}</button></span>
        <span class="pick slot">1개 더 고를 수 있어요</span>
      </div>
      <button class="btn primary wide">고르기 완료 <span class="meta num">2/3</span></button>
    </div>
  </main>
</div>
<style>
  .page {{ gap: var(--s8); }}
  .intro {{ display: grid; gap: var(--s2); }} .intro .field {{ margin-top: var(--s3); }}
  .recent, .menu {{ display: grid; gap: var(--s4); }}
</style>''')

# 별로
cands = ["김치찌개","물냉면","마라탕","치즈돈가스","초밥","짜장면","떡볶이","규동","파스타"]
own, meh = {"김치찌개","물냉면"}, {"마라탕","초밥","떡볶이"}
cards = "".join(food(n, "own" if n in own else "meh" if n in meh else "") for n in cands)
open("src/03-dislike.html","w").write(f'''<!-- title:별로 v2 — 3개 고름, 내 메뉴는 고를 수 없음 -->
<div class="app">
  {bar("빼고 싶은 메뉴","1/2",["done","now",""])}
  <main class="page">
    <section class="intro"><h1 class="title-l">별로인 메뉴가 있나요?</h1><p class="sub">오늘 먹고 싶지 않은 메뉴를 모두 골라 주세요.</p></section>
    <div class="grid3">{cards}</div>
    <div class="dock"><button class="btn primary wide">다음 <span class="meta num">3개</span></button></div>
  </main>
</div>
<style>.intro {{ display: grid; gap: var(--s2); }}</style>''')

cards = "".join(food(n, "vetoed" if n == "마라탕" else "") for n in ["마라탕","초밥","떡볶이"])
open("src/04-veto.html","w").write(f'''<!-- title:꼭 빼기 v2 — 별로 3개 중 1개 -->
<div class="app">
  {bar("빼고 싶은 메뉴","2/2",["done","now",""])}
  <main class="page">
    <section class="intro"><h1 class="title-l">그중 꼭 빼고 싶은 메뉴는?</h1>
      <p class="sub">한 명이라도 꼭 빼면 후보에서 사라져요.<br>같이 먹기 어려운 메뉴만 골라 주세요.</p></section>
    <div class="grid3">{cards}</div>
    <p class="note small muted"><svg class="icon"><use href="icons.svg#info"/></svg>누가 무엇을 뺐는지는 다른 사람에게 보이지 않아요.</p>
    <div class="dock"><div class="row-btns"><button class="btn secondary">이전</button><button class="btn primary wide">제출하기</button></div></div>
  </main>
</div>
<style>.intro {{ display: grid; gap: var(--s2); }} .note {{ display: flex; gap: 6px; align-items: center; }} .note .icon {{ width: 16px; height: 16px; }}
  .row-btns .secondary {{ flex: 0 0 96px; }}</style>''')
print("ok")
