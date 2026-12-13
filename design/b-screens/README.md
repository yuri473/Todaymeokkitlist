# B 담당 화면 시안과 적용 경로 (작업 9)

A가 공통 디자인(v1)에 맞춰 만든 시안입니다. **기능 구현은 B 담당**이며, 이 폴더와 `app.css`의 공통 컴포넌트에는 동작 코드가 없습니다.

- 기준: 서비스 명세 §12·§15·§16, UX U02·U14·U15, B_REFERENCE_GUIDE_v1.1 §5
- 시안은 제품 CSS(`app/src/main/resources/static/css/app.css`)를 그대로 씁니다. 시안의 마크업을 템플릿에 옮기면 같은 모양이 나옵니다.
  - `_frame.css`는 시안 보드 전용(휴대폰 틀)이니 옮기지 마세요.
- 다시 만들기: `python3 battle.py`, `python3 account.py`
- 캡처: `shots/`. 화면 하나씩 390px로 찍었고, `*-board.png`는 화면을 모아 놓은 보드입니다.
- 시안 안의 회색 점선 아래 작은 글씨(`.note-b`)는 B에게 남기는 설명입니다. 제품 문구가 아닙니다.
- 음식 그림은 v1의 이모지와 파스텔 접시 방식입니다. 실제 사진은 후속 작업입니다.
- 종목 이름은 `[종목 이름]`으로 비워 두었습니다. 아래 결정 사항 D1을 보세요.

## 화면 목록

| ID | 화면 | 상태 |
|---|---|---|
| B1 | 게임 탭: 메뉴 배틀 진입 | 공통 5탭(게임 활성), 생성·코드 입장, 기록 저장 안 함 안내 |
| B2 | 배틀 대기실 | 링크 복사 우선, 코드 접힘, 후보 카드와 응원 인원, 내 응원(노란 스티커), 후보 추가 칸, 준비 목록(완료/고르는 중) |
| B3 | 다른 메뉴 추가 시트 | 입력, 사진 고르기(선택 사항, `사진 없이`), 출처 표시 자리, `추가하고 응원하기` |
| B4 | 조기 마감 확인 | 미준비 인원 안내, 준비자만 참가 |
| B5 | 종목 공개 | 처음 공개, 규칙 한두 줄, 내 응원 메뉴, 준비 인원 |
| B6 | 플레이 → 대기 | 탭 숨김, 큰 조작 버튼, 다른 참가자 제출·진행·연결 끊김 |
| B7 | 결과: 승리 | 이긴 메뉴 사진과 이름, 실제 승자와 기록, 무기록 표시 |
| B8 | 결과: 모두 같은 응원 | 게임 생략 |
| B9 | 공동 1등, 다른 메뉴 | 해당 참가자만 재대결 |
| B10 | 결과: 유효 기록 없음 | 승리로 표시하지 않음 |
| C1 | 로그인 | 폼 위 오류 띠, 항목 오류 |
| C2 | 회원가입 | 항목 아래 오류와 도움말 |
| C3 | 프로필 계정 설정 | 닉네임 저장 폼(B 추가분), 저장 알림 |
| C4 | CSV 올리기 | 고르기 칸, 줄별 오류와 전체 롤백 안내, 성공 |
| E1~E5 | 오류 | 404, 403, 방 입장 불가(시작·종료·만석), 500(요청 번호), 연결 끊김 띠 |

## 공통 컴포넌트 (app.css "공통 컴포넌트 (B 담당 화면용)" 절)

| 클래스 | 쓰임 |
|---|---|
| `.page-head` `.kicker` | 화면 제목 묶음 |
| `.invite-box` | 초대 링크 복사 버튼과 접힌 코드(`details`) |
| `.cheer-grid` + `.menu-card` + `.cheer-count .faces i(.me)` | 후보 카드. 내 응원은 `aria-pressed="true"`(노란 스티커) |
| `.add-card` | 점선 `다른 메뉴 추가하기` 칸 |
| `.menu-photo.none[data-initial]` | 사진 없이 추가한 후보(첫 글자) |
| `.ready-list` + `.state-chip(.ready/.wait/.off)` | 후보와 분리한 참가자 준비 상태. 글자와 표시로 구분하며 색에만 의존하지 않음 |
| `.expand-panel.sheet` + `.sheet-scrim` + `.grabber` | 아래에서 올라오는 시트(A의 계열 펼치기와 같은 것) |
| `.photo-picker` | 라디오 방식 사진 고르기, `.skip`은 `사진 없이`, `.photo-source`는 출처 표시 |
| `dialog.confirm` | 확인 창. `showModal()`과 `::backdrop` 사용 |
| `.game-stage` `.game-name` `.game-rule` `.game-display` `.my-cheer` | 게임 무대(어두운 판, 노란 조작 버튼) |
| `.winner` `.scoreboard li(.top/.none)` | 승리 메뉴와 실제 기록 |
| `.auth-card` `.field-error` `.field-hint` `.auth-switch` | 인증·계정 폼. 오류 칸에는 `aria-invalid`와 `aria-describedby` |
| `.upload-box` `.row-errors` | CSV 올리기 |
| `.banner(.ok/.error)` `.toast` | 알림 띠와 짧은 알림 |
| `.error-page` `.error-plate` `.code` | 오류·안내 화면 |
| `.tabbar` | `fragments/layout :: tabbar('game')`. 탐색 화면에만 쓰고, 플레이 중에는 넣지 않음 |
| `.bottom-bar` + `.dock-row` | 집중 화면 하단 행동 |

음식 그림: `FoodArt.decorate(span, name)`(`/js/food-art.js`, layout에서 로드). 실제 사진이 로드되면 `has-img` 클래스를 붙이세요.

## 적용 경로 (B 구현 시)

1. **게임 탭**
   - 하단 탭의 `게임`은 지금 `/games/standalone.html`(기존 독립 게임)을 가리킵니다(`fragments/layout.html`).
   - 배틀 진입 URL이 정해지면 이 한 줄만 바꾸면 됩니다. 결정 사항 D4입니다.
2. **배틀 화면**
   - 새 템플릿(예: `templates/battle/*.html`)에서 `layout :: head`, `layout :: header`를 씁니다.
   - 진입 화면에만 `layout :: tabbar('game')`를 붙이고, 대기실·플레이·결과에는 탭을 넣지 않습니다(U02).
   - 문구는 `messages*.properties`에 키를 **추가**합니다. JS 문구는 `js.` 접두사를 붙입니다.
3. **로그인·회원가입**
   - 현재 `auth/login.html`, `auth/signup.html`은 `.form-card`로 이미 v1 모양이 납니다.
   - 항목별 오류를 넣을 때 C1·C2처럼 `.field-error`와 `aria-invalid`를 씁니다.
4. **프로필**
   - `/profile` 셸(`ProfileController`, `templates/profile.html`)은 A가 만들었습니다. 이미 있는 기능만 담겨 있습니다(로그인·가입·로그아웃·언어·내 메뉴 목록).
   - 닉네임 수정 등 계정 관리는 B가 이 템플릿의 회원 영역에 C3처럼 추가합니다.
5. **CSV·오류**
   - 방 설정 CSV(`rooms/room.html`의 `.csv-box`)와 `error.html`, `rooms/notice.html`은 C4·E1~E4의 클래스를 그대로 붙이면 됩니다.
6. 공유 파일(app.css, layout.html, messages)을 바꿀 때는 기존 규칙대로 먼저 공유합니다.

## 결정이 필요한 사항 (임의로 정하지 않음)

| ID | 항목 | 시안 처리 |
|---|---|---|
| D1 | 실력 게임 종목 수와 종류(5초 맞추기 외 반응속도·타이밍·순서 기억 추가 여부) | `[종목 이름]` 자리만 둠 |
| D2 | 외부 이미지 검색 공급자, 요금·쿼터·약관·핫링크·캐시 허용 범위 | 사진 고르기 UI와 출처 표시 자리만 둠. 사진 없이 진행 가능 |
| D3 | 온라인(서버 메모리) / 로컬(서버·DB·로그인 없음) 실행 모드를 사용자 화면에 어떻게 노출할지 | 시안은 온라인 기준. 로컬 진입점은 넣지 않음 |
| D4 | 배틀 진입 URL, 기존 `/games/standalone.html`(자유 게임) 처리 | 탭 링크는 기존 경로 유지 |
| D5 | 최소 인원(2명 방향), 조기 마감 뒤 1명 이하일 때 종료·재개 | B4에 미준비 안내만 |
| D6 | 무기록 재시도, 재대결 종목·횟수 제한 | B9·B10에 상태만 |
| D7 | 측정 정밀도, 기기 동기화, 중복·부정 제출 방지 | 표현 없음 |
| D8 | 프로필 계정 기능 범위(닉네임 변경 허용 여부 등) | C3에 닉네임 폼만 예시 |
