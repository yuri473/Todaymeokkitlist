# 오늘 뭐 빼? · 개발 명세서

버전 2.0 · 2026-11-27 · 구현 에이전트 전달용

## 1. 사용자 흐름과 구현 범위

식사 한 번마다 새 방과 새 링크를 만든다. 누구나 로그인 없이 닉네임만으로 방을 만들고 초대·투표·최종 결정까지 할 수 있다. 홈에는 방 만들기, 링크 입장, 진행 중인 방 이어서 하기, 메뉴 안에 내 기록·미니게임·언어 설정을 둔다. 로그인 안내는 내 기록을 열 때만 표시한다. 모임 초대 링크에서는 계정으로 가입하기 위해 로그인 화면을 열 수 있다. 노라보자의 빠른 방 생성, 웹 링크 입장, 진행 상태와 다음 행동 표시를 참고한다. [노라보자 공식 앱 소개](https://play.google.com/store/apps/details?hl=ko&id=com.ddangjihae.noraboja)

| ID | 기능 |
|---|---|
| FR-01 | 게스트 시작·재접속, 가입·로그인, 활동 자동 가져오기, 내 기록 |
| FR-02 | 새 방·초대·멤버 고정·방장 넘겨받기 |
| FR-03 | 1차 메뉴 제안, 2차 메뉴 제외, 확정과 조기 마감 |
| FR-04 | 3차 최종 결정, 다수결 또는 동시 게임, 결과 공개 |
| FR-05 | 개인 메뉴 목록, 선택적 모임 공유, 교체 추천 |
| FR-06 | 후보 CSV 업로드, 결과 CSV 다운로드 |
| FR-07 | 독립 미니게임 4종과 한국어·영어 UI |
| FR-08 | 별도 Menu Data Builder, SQL 저장 및 실행 증빙 |

**출처** · 교수님 배포 [2026-2학기] 웹 프로그래밍 - 기말 프로젝트 평가 기준.pdf, 1–3쪽. 2쪽의 변경 가능성 안내 및 추가 프로그램 배점은 교수님 판단을 따른다.

## 2. 교수님 평가 항목 대응표

| PDF 위치 | 기준 및 배점 | 구현·제출 증빙 |
|---|---|---|
| p.1 서두 | 자유 주제. 현실 또는 연구·개발 분야에 적용할 웹 서비스. 웹 앱 형태도 가능 | 여러 사람의 메뉴 선택 상황을 두 브라우저 세션으로 시연 |
| p.1 기본 1 | 참신성 또는 현실성 20점. 분야 간 응용, 실사용 가능성, 유사 주제라도 완성도에 따른 현실성 인정. 재미·신선함·창의성·생활 편의가 판단 근거 | 후보 제안, 제외, 공동 결정의 세 단계. 초대→제출→공통 후보를 시연하고 실제 소규모 사용 사례를 기록 |
| p.1 기본 2 | 구조 10점. Spring Boot 3계층 + 도메인 + DB 확인. 응용 분야에 따라 계층 예외 가능. REST 활용을 부분 평가하며 자원과 HTTP 규칙을 중시 | Controller → Service → Repository, Entity/DTO 및 MySQL 마이그레이션. 방·참여·투표·파일 URI와 GET/POST/PUT/DELETE를 시연 |
| p.1 기본 3-1 | 핵심 기능 30점의 세부 항목. 컨트롤러에 의한 제어 | MVC의 폼 및 화면 컨트롤러와 REST 컨트롤러 시연 |
| p.1 기본 3-2 | 다양한 폼 입출력, 검증, 보안, 예외 처리, 로그. 다국어는 옵션 | 가입·입장·투표 폼, 경계값 오류, 접근제어와 CSRF, 오류 ID로 로그 확인. 한국어 기본, 영어 전환을 제출 목표에 포함 |
| p.1 기본 3-3/4 | DB 구성 및 처리, 입력·출력 HTML 페이지 구성 | 방·투표·결과 데이터와 재시작 후 결과를 확인. HTML 폼과 결과 표 시연 |
| p.1 기본 3-5 | 필수 개발. 회원/비회원 접근을 구분하는 로그인, 회원가입, 파일 업로드/다운로드 | 게스트 방 생성·투표와 가입/로그인→내 기록·모임 접근 비교. CSV 파일을 실제 선택해 업로드하고 결과 CSV를 열어 확인 |
| p.1 기본 4 | 구두 발표 10점. PPT 3점(개발 이유·목적·핵심 기능, 간결하게), 질문 답변 7점(구두시험, 로직 중심) | 10분 이내 계획과 질의 대비 항목은 §13 |
| p.2 추가 1 | DB 데이터 구성(생성)용 프로그램 20–30점. 생성 과정의 의미와 DB 저장 데이터 생성 프로그램이 평가 대상. 센서 수집, 외부 DB 변환, 분석 결과 저장 등이 예시. 서비스 목적과 무관한 랜덤값은 의미 없음. 수동 입력은 양·질에 따라 일부 점수, 원본 그대로 사용하면 추가 점수 없음. 가입·로그인용 DB 생성 알고리즘은 제외 | 독립 Java CLI에서 입력→별칭 통합→분류 및 보류→정제 리포트→MySQL 저장을 재현. 원본/출력/코드/실측 집계 제출 |
| p.2 추가 2 | DB 데이터와 무관한 추가 프로그램 20점. 사이트와 관련된 별도 프로그램. 기본 웹사이트 로직 및 무관한 부가 프로그램은 제외. 브라우저 게임·에디터·컴파일러 연결 등이 예시 | 서버·DB 없이 standalone.html에서 독립 게임을 열고 같은 게임을 방 생존 후보로 시연 |
| p.2 추가 3 | 상업적 또는 학술적 가치 5점. 서비스의 상업적 가치 또는 서비스·기술의 학술적 가치 판단 | 학생 모임이나 동아리에서 의사결정에 적용. 비교 시연 시 결정 소요 시간·재투표 횟수의 관측 방법과 실제 결과만 제시 |
| p.2 추가 4 | 웹 페이지 완성도 5점. 오류 없는 정상 동작, 검증·예외 등 세부 구현, 디자인 완성도 | §11 통과 기록과 모바일·빈 상태·전원 탈락·만료 화면 |
| p.3 제출 1–2 | 10월 26일~12월 18일. 웹사이트 export 파일, DB 파일(보통 .db, 일반 DB는 다른 포맷 가능), 10분 이내 PPT를 단일 압축. 발표를 포기해도 사이트 설명 자료 필수 | 실행 가능한 Gradle 소스 export와 MySQL SQL 덤프, PPTX를 ZIP에 포함 |
| p.3 발표 1–3 | 같은 기간 중 일정 협의. 완성 후 LMS 제출, 메일·카카오톡·LMS 메시지 중 하나로 날짜/시간 예약. 선택 사항이며 미발표 시 제출물로만 평가, 코드·동작 오류나 이해되지 않는 기능은 미구현 판단, 발표 점수 없음. 일찍 예약 권장 | LMS 마감 시각과 파일명 규칙은 실제 공지에서 확인. 예약 담당자 지정 |

기본 최대 70점, 추가 50–60점 항목에 대응한다. 추가 프로그램 인정 및 실제 배점은 교수님 판단이다.

## 3. 기술·구조·권한

Java 17, Spring Boot 3.x, Gradle Wrapper, MySQL 8.x, Flyway, Spring Data JPA, Thymeleaf, HTML/CSS/바닐라 JS Fetch, Spring Security, Bean Validation, JUnit 5. 호환 버전을 Wrapper·빌드 파일에 고정. Gradle 모듈은 app과 data-builder. Controller가 HTTP/DTO와 뷰, Service가 권한·상태·트랜잭션, Repository가 조회·저장, domain이 Entity·규칙을 담당한다. JPA ddl-auto=validate, open-in-view=false. DB 및 API UTC, ISO 8601, 화면 Asia/Seoul. 서버 시각은 주입된 Clock으로 테스트한다.

| 기능 | 허용 주체 |
|---|---|
| 홈, 방 생성·입장, 독립 게임 | 누구나. 참여 시 닉네임과 참여 신원 필요 |
| 진행 화면, 자기 제출, 최종 상세 | 해당 방의 활성 참여자 또는 과거 결과 접근권을 이어받은 계정 |
| 방 설정, CSV 입출력, 시작·조기 마감·게임 방식 선택 | 현재 방장 |
| 내 기록, 개인 메뉴 목록, 모임 가입 | 로그인 계정 |
| 메뉴 목록 수정, 초대 링크 재발급, 멤버 내보내기 | 목록 소유자 |
| 공동 메뉴로 새 방, 날짜·최종 메뉴 요약 | 현재 모임 멤버 및 소유자 |

게스트 최초 쓰기에서 32바이트 CSPRNG 토큰을 발급한다. 브라우저에는 HttpOnly·SameSite=Lax 쿠키, DB에는 SHA-256 해시. 7일 유휴 만료 기본값, 성공한 게스트 진행 행동에서 갱신. HTTPS에서 Secure. 쿠키 삭제·기기 변경 시 게스트 복구는 지원 범위 밖이다. 방 코드나 닉네임은 권한을 주지 않는다. 로그인 시 세션 ID를 재발급한다. 회원 ID는 소문자 ASCII 4–24자, 표시명 2–20자, 비밀번호 최소 10자 및 UTF-8 72바이트 이하, BCrypt. 로그아웃은 POST, 로그인한 계정의 활동을 이후 게스트로 노출하지 않는다.

로그인 성공 시 같은 브라우저의 **모든** 생성·참여 기록을 계정에 자동 가져온다. 내 기록에서 로그인했으면 가져온 고유 방 수와 함께 내 기록으로 돌아간다. 진행 중 방 먼저, 이 구역에서만 현재 방장 표시. 완료 방은 제목·날짜·최종 메뉴(결정 없음 포함). 다른 기기에서 동일 계정으로 이어간다.

- 방별로 계정 자리가 없다면 게스트 참여 행의 신원을 계정으로 변경한다. 있으면 계정 자리를 대표로 두고 게스트 자리를 비활성화한다. 이미 집계한 단계의 표·닉네임·결과 스냅샷은 유지한다. 아직 집계하지 않은 단계에서 표가 2개면 확정 시각이 더 최근인 표 한 장만 반영하며, 시각이 같으면 증가 정수 ID가 큰 표를 쓴다. 표 하나면 그대로 반영한다. 응원이나 준비도 같은 자리로 중복 집계하지 않으며 게임 시작 시 고정한 플레이 슬롯은 이미 진행 중인 경기에서 유지하되 같은 로그인 신원이 새 기록을 두 번 제출할 수 없게 한다. 충돌한 게임 슬롯은 완료 기록 우선, 두 기록 모두 있으면 최신 것만 집계한다.
- 현재 방장인 게스트가 합쳐지면 계정이 이어받는다. 이미 방장 권한이 다른 참여자에게 넘어갔다면 그 사람을 유지한다. 고정 멤버의 활성 인원수를 재계산하고 합친 뒤 전원 제출 상태면 즉시 마감한다. 계정에 귀속된 브라우저 토큰은 가져오기 성공 후 교체하여 로그아웃 뒤 이전 방을 게스트로 열지 못하게 한다.
- 가져오기는 토큰 범위, 방 ID 오름차순 잠금, 유일 제약으로 한 번만 적용한다. 실패 시 부분 가져오기 없이 롤백하고 재시도할 수 있게 한다. 집계 스냅샷을 계정 이전과 별도로 유지한다.

## 4. 방 상태와 표 확정

| 상태 | 전이·행동 |
|---|---|
| LOBBY | 닉네임 입장, 제목·목록·CSV 변경. 방장 시작 시 2–12명과 제안 메뉴 원본 고정 |
| SUGGEST | 최대 3개 제안. 0개 확정 가능. 합집합이 비면 NO_SUGGESTIONS, 아니면 VETO |
| NO_SUGGESTIONS | 방장이 이전 표를 지우지 않고 제안 차수 +1로 다시 열거나 결정 없이 종료 |
| VETO | 메뉴별 이유 1개 이하로 개수 제한 없이 제외. 생존 0개면 종료, 1개면 자동 확정, 복수면 CHOOSE |
| CHOOSE | 방장이 다수결 또는 게임을 선택 |
| MAJORITY | 생존 메뉴 중 1개. 단독 1위 종료, 공동 1위만 SUPPORT |
| SUPPORT | 최대 20초 한 메뉴 응원. 전원 선택 또는 만료 시 게임 배정 |
| LADDER_PICK / SKILL_READY / SKILL_PLAY / GAME_REVEAL | §6 규칙 |
| CLOSED | 최종 메뉴 또는 사유, 완료된 단계와 결과 재조회 |

방 제목은 자동 생성하고 대기실의 방 설정에서 제목·CSV·모임을 수정한다. 방 코드 80비트 난수, Crockford Base32 16자. 링크 신규 입장은 대기실만 허용, 시작 이후에는 기존 참여자만 복귀. 종료 링크의 비참여자에게는 종료 안내만 반환한다. 가까운 상태 변경에서 이미 같은 액션이 적용되었다면 현재 상태를 반환하거나 409로 새로고침을 안내한다.

SUGGEST·VETO·MAJORITY는 단계별 한 번 확정한다. 전원 확정 시 자동 진행, 방장은 한 표 이상 있으면 조기 마감 가능. 미제출은 해당 단계에서만 제외한다. 2차만 확정 확인창, 나머지는 버튼 위 안내로 즉시 확정. 조회·폴링은 활동 시간에 포함하지 않는다. 신규 입장·확정·방 설정·방장 넘겨받기·게임 준비·기록 접수 같은 성공한 진행 행동만 last_activity_at을 갱신한다. 24시간 활동이 없으면 결정 없이 CLOSED, 이미 마친 단계 결과는 유지. 앱 내부 자동 타이머 전이는 사용자 활동으로 계산하지 않는다.

방장 접속 여부는 화면이 열린 동안 보내는 heartbeat로 확인한다. 기본값 15초마다 전송, 최근 45초 이내 heartbeat가 있으면 현재 접속 중. 방장의 마지막 접속 증거로부터 120초 이상 지나면 접속 중인 활성 참여자 중 입장이 가장 빠른 한 명에게 넘겨받기를 허용한다. 넘겨받기 검증과 변경은 같은 방 잠금에서 수행한다. 기존 방장은 일반 참여자로 돌아온다. heartbeat는 방 만료를 연장하지 않는다.

2차 이유는 PREFERENCE(선호)와 CANNOT_EAT(먹을 수 없음) 중 하나다. 이유 설명이나 알레르기 상세 입력은 받지 않는다. 한 사람이라도 제외한 메뉴는 탈락한다. 생존 후보를 먼저 보여주고, 당시 참여자에게만 ‘빠진 메뉴 보기’에서 이유별 인원과 닉네임을 제공한다. 확정 버튼 위에 마감 후 공개 범위를 표시한다. 마감 전에는 제출 여부·제출 인원만 보여준다. 2차 필터는 전체 / 내가 고른 메뉴 / 내가 뺀 메뉴. 초기 설정이나 CSV의 후보는 1차에서 누군가 제안했을 때만 2차에 간다. 12명 × 3개, 중복 제거 후 최대 36개를 그대로 유지한다.

## 5. 대표 메뉴·모임

| 분류 | 기본 표시명 / 영어 |
|---|---|
| 한식 | 떡볶이 / Tteokbokki, 김밥 / Gimbap, 김치찌개 / Kimchi Stew, 삼겹살 / Grilled Pork Belly, 국밥 / Gukbap, 비빔밥 / Bibimbap, 닭갈비 / Dakgalbi |
| 중식 | 짜장면 / Jajangmyeon, 짬뽕 / Jjamppong, 마라탕 / Malatang |
| 일식 | 초밥 / Sushi, 라멘 / Ramen, 돈가스 / Pork Cutlet |
| 양식 | 피자 / Pizza, 파스타 / Pasta, 햄버거 / Burger |
| 기타 | 치킨 / Fried Chicken, 쌀국수 / Pho, 샤브샤브 / Shabu-shabu, 샐러드 / Salad |

기본은 대표 메뉴 20개. 계정이 모임 목록을 선택하면 그 목록의 20개로 시작하며, CSV 항목은 같은 목록에 합친다. 전체·한식·중식·일식·양식·기타 필터. ‘다른 메뉴 추가’에서 이름을 입력하면 카탈로그 일치 항목을 우선 표시하고, 없으면 직접 추가할 수 있다. 직접 추가한 메뉴는 제안 3개 중 하나다. 입력 단계에서 대표 메뉴와 별칭을 검색하며, NFKC·공백 압축·Locale.ROOT 소문자화 및 승인된 별칭으로 중복을 합친다. 돈까스와 돈가스는 같은 메뉴, 치즈돈가스는 별개. 제안은 서버가 확정할 때 직접 추가 항목까지 원자적으로 저장한다.

로그인한 사용자가 개인 목록을 만들면 대표 20개를 채운다. 멤버 초대는 선택이다. 소유자가 재발급하기 전까지 여러 명이 사용할 수 있는 모임 링크를 발급한다. 초대받은 사람은 로그인 후 안내를 보고 ‘모임 가입’을 누른다. 링크 재발급 시 이전 토큰은 즉시 무효. 소유자만 목록을 수정하고 멤버는 목록으로 새 방을 만들 수 있다. 목록 선택은 대기실만 가능하며 시작 후 방의 메뉴는 목록 편집 영향을 받지 않는다.

현재 멤버는 가입 전 기록까지 날짜와 최종 메뉴 요약을 본다. 방의 세부 내용은 당시 참여자만 접근한다. 탈퇴 또는 내보내기 후 목록과 공동 요약 권한은 즉시 사라지고 직접 참가한 방은 내 기록에 남는다. 소유자 이전과 모임 삭제는 이번 버전에서 제외한다. 최근 완료 방 5개 중 최소 2개에서 제안 합집합에 든 동일 메뉴가 현재 20개에 없으면 교체 추천한다. 같은 방에서 여러 사람이 고른 메뉴도 1회로 센다. 소유자가 교체를 선택해야 반영, 항상 20개 및 중복 없음. 동률 추천은 빈도 내림차순, 메뉴명 순이다.

## 6. 게임 엔진과 화면 동기화

3차에서 게임을 선택하거나 다수결 공동 1위가 나오는 즉시 해당 후보의 SUPPORT를 연다. 종류를 숨긴 상태에서 고정 참여자가 20초 동안 메뉴 한 개를 응원한다. 최초 응원 선택을 확정으로 사용한다. 전원이 선택하거나 기한이 지나면 룰렛·자동 핀볼·5초 맞추기·사다리타기 중 하나를 서버가 균등 배정하고 바로 공개한다. 별도의 방장 시작 버튼은 두지 않는다. 살아남은 후보가 2–36개인 한 경기를 진행한다.

| 게임 | 서버에서 결정하는 규칙 | 브라우저 표시 |
|---|---|---|
| 룰렛 | 응원자 수 비례 난수. 응원이 전혀 없으면 후보 균등 | 가중 칸을 표시하고 선택된 칸에서 정지 |
| 자동 핀볼 | 룰렛과 동일 확률로 도착 메뉴 확정 | 공을 자동 낙하시키고 같은 결과 재생. 물리 프레임이 승자를 바꾸지 않음 |
| 사다리타기 | 응원자 수만큼 도착 슬롯을 만들고 서버에서 균등 셔플. 0응원이면 후보당 슬롯 1개. 같은 눈에 보이는 출발 칸 수로 배치 | 번호만 공개, 방장 선택 후 가로 연결과 도착 공개. 20초 지나면 서버가 번호 균등 선택. 가로선은 인접 슬롯 교환으로 경로 생성 |
| 5초 맞추기 | 실제 기록 기반. 응원자는 자신의 팀에서만 한 번 참가 | 모두 동일 준비 상태와 시작 예정 시각 확인. 각 기기에서 별도로 오차 측정 |

운 게임에 하나라도 응원이 있으면 0명인 후보의 확률은 0이다. 결과 난수·경로 선택 정보는 서버에서 한 번만 확정하고 재시도·새로고침 시 같은 결과를 제공한다. 운 게임의 승자가 정해지면 GAME_REVEAL에서 게임 종류·경로와 공개 예정 시각을 전달한다. 연출 종료 시 CLOSED와 최종 결과를 표시한다. 경로에 필요한 승자 정보는 GAME_REVEAL부터 제공하고, 그 전에는 숨긴다. 애니메이션 기본 4초, 모션 감소 설정에서는 정적 결과를 허용한다. 모든 참여자가 서버의 배정·진행 상태·결과를 같은 순서로 읽는다.

**5초 맞추기**는 응원자가 없으면 즉시 전체 후보 균등 룰렛. 응원자가 있으면 전원 준비 또는 방장의 ‘준비한 사람만 시작’을 기다린다. 준비자 0명일 때 방장은 ‘룰렛으로 정하기’를 누를 수 있다. 준비 멤버를 고정하고 서버가 시작 예정 시각을 기본 5초 뒤로 예약한다. 클라이언트는 API의 serverTime 및 요청 왕복 시간을 참고해 예정 시각을 자기 performance.now() 기준으로 매핑하고 3·2·1을 표시한다. 시작 후 숫자를 숨기고 브라우저 내 단조 시계에서 Stop 입력까지 경과 밀리초를 잰다. 시작이 지나서 화면을 새로 열거나 새로고침하면 관전. 기존 기록 유지. 접속 지연은 출발 표시 시각에 영향을 줄 수 있지만 정지 요청의 네트워크 시간은 기록에 더하지 않는다.

누르기는 0–10,000ms 안에서 한 번. 기본 전송 여유 2초, 서버는 예정 시각 전·최종 기한 후 제출과 다른 슬롯 제출·중복을 거절한다. 전원 기록 수신 즉시 집계하거나 전송 여유 종료 시 집계한다. 브라우저의 경과 시간은 수정 가능한 클라이언트 입력이므로 경쟁용 부정 방지 수준을 보장하지 않는다. 오차 = abs(elapsedMs − 5000). 기록이 없는 사람은 평균 분모에서 제외. 팀 평균 비교는 합계×상대 유효인원으로 정수 비교하고 표시만 반올림. 한 팀만 유효하면 그 팀이 승리. 동점은 공동 1위 메뉴만 균등 룰렛, 기록 0개 또는 방장 예외 선택 시 게임 시작 후보 전체 균등 룰렛. 5초 결과는 닉네임별 오차, 팀 평균, 유효 기록 인원과 우승을 당시 방 참여자에게 공개한다. 3차 기록에는 결정 경로도 표시한다.

**독립 미니게임**은 홈 메뉴에서 4종 중 직접 선택한다. standalone.html과 상대 경로의 로컬 CSS/JS만으로 file://에서 동작한다. 룰렛·핀볼·사다리에는 직접 입력 또는 샘플 메뉴 2–36개를 사용하며 기본 균등 추첨. 5초는 한 기기에서 메뉴별로 번갈아 카운트다운→기록 측정, 최소 오차 메뉴가 승리, 동률 균등 추첨. 10초 초과는 기록 없음, 모두 기록 없음은 다시 시작 안내. 공유 가능한 계산·렌더링 코어는 앱과 같은 소스에서 제공하고, 독립 모드에 API·DB·로그인을 두지 않는다.

## 7. MySQL 초기 스키마

utf8mb4, InnoDB, MySQL CHECK 지원 버전. 각 SQL 문은 Flyway migration으로 실행한다. 아래 JSON 열은 타입·항목 수를 DTO/Service에서 검사한다. 방 상태 변경은 게시된 state_version과 서버 상태를 기반으로 검증한다. 방·참여·제출·결과의 전체 변경은 방 행을 SELECT FOR UPDATE로 잠가 READ COMMITTED에서 처리한다. 타이머는 1초 스케줄러와 액션 전 기한 검사를 병행한다. 기한이 지난 후 들어온 쓰기가 실패해도 타이머 전이는 커밋한다.

~~~sql
CREATE TABLE app_user (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, username VARCHAR(24) NOT NULL UNIQUE,
 display_name VARCHAR(20) NOT NULL, password_hash VARCHAR(100) NOT NULL
);
CREATE TABLE guest_identity (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, token_hash BINARY(32) NOT NULL UNIQUE,
 expires_at DATETIME(6) NOT NULL, claimed_by BIGINT,
 FOREIGN KEY (claimed_by) REFERENCES app_user(id)
);
CREATE TABLE menu (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 canonical_key VARCHAR(120) COLLATE utf8mb4_bin NOT NULL UNIQUE,
 name VARCHAR(60) NOT NULL, name_en VARCHAR(100), category VARCHAR(20) NOT NULL,
 allergen_status VARCHAR(10) NOT NULL DEFAULT 'UNKNOWN', allergen_tags JSON NOT NULL,
 source_ref VARCHAR(255) NOT NULL, default_position SMALLINT UNIQUE
);
CREATE TABLE menu_alias (
 alias_key VARCHAR(120) COLLATE utf8mb4_bin PRIMARY KEY, menu_id BIGINT NOT NULL,
 FOREIGN KEY(menu_id) REFERENCES menu(id)
);
CREATE TABLE menu_group (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, owner_id BIGINT NOT NULL,
 name VARCHAR(40) NOT NULL, invite_hash BINARY(32) UNIQUE,
 FOREIGN KEY(owner_id) REFERENCES app_user(id)
);
CREATE TABLE group_member (
 group_id BIGINT NOT NULL, user_id BIGINT NOT NULL, joined_at DATETIME(6) NOT NULL,
 PRIMARY KEY(group_id,user_id),
 FOREIGN KEY(group_id) REFERENCES menu_group(id), FOREIGN KEY(user_id) REFERENCES app_user(id)
);
CREATE TABLE group_menu (
 group_id BIGINT NOT NULL, position SMALLINT NOT NULL CHECK(position BETWEEN 1 AND 20),
 menu_id BIGINT NOT NULL, PRIMARY KEY(group_id,position), UNIQUE(group_id,menu_id),
 FOREIGN KEY(group_id) REFERENCES menu_group(id), FOREIGN KEY(menu_id) REFERENCES menu(id)
);
CREATE TABLE battle_room (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 code CHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
 group_id BIGINT, title VARCHAR(40) NOT NULL, host_participant_id BIGINT,
 state VARCHAR(24) NOT NULL, state_version INT NOT NULL DEFAULT 0,
 created_at DATETIME(6) NOT NULL, last_activity_at DATETIME(6) NOT NULL,
 phase_due_at DATETIME(6), closed_at DATETIME(6), close_reason VARCHAR(24),
 INDEX room_expiry(state,last_activity_at), INDEX room_timer(phase_due_at),
 INDEX group_history(group_id,closed_at),
 FOREIGN KEY(group_id) REFERENCES menu_group(id)
);
CREATE TABLE participant (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL, user_id BIGINT,
 guest_id BIGINT, merged_into BIGINT, nickname VARCHAR(20) NOT NULL,
 joined_at DATETIME(6) NOT NULL, last_seen_at DATETIME(6) NOT NULL,
 UNIQUE(room_id,id), UNIQUE(room_id,user_id), UNIQUE(room_id,guest_id),
 CHECK ((user_id IS NULL) <> (guest_id IS NULL)),
 FOREIGN KEY(room_id) REFERENCES battle_room(id), FOREIGN KEY(user_id) REFERENCES app_user(id),
 FOREIGN KEY(guest_id) REFERENCES guest_identity(id),
 FOREIGN KEY(room_id,merged_into) REFERENCES participant(room_id,id)
);
ALTER TABLE battle_room ADD FOREIGN KEY(id,host_participant_id) REFERENCES participant(room_id,id);
CREATE TABLE room_menu (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL, catalog_menu_id BIGINT,
 name_key VARCHAR(120) COLLATE utf8mb4_bin NOT NULL,
 name VARCHAR(60) NOT NULL, name_en VARCHAR(100), category VARCHAR(20) NOT NULL,
 origin ENUM('DEFAULT','GROUP','CSV','CATALOG','CUSTOM') NOT NULL, position SMALLINT NOT NULL,
 UNIQUE(room_id,id), UNIQUE(room_id,name_key), UNIQUE(room_id,position),
 FOREIGN KEY(room_id) REFERENCES battle_room(id), FOREIGN KEY(catalog_menu_id) REFERENCES menu(id)
);
CREATE TABLE room_phase (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL,
 kind ENUM('SUGGEST','VETO','MAJORITY') NOT NULL, attempt INT NOT NULL,
 opened_at DATETIME(6) NOT NULL, closed_at DATETIME(6),
 candidates JSON NOT NULL, outcome JSON,
 UNIQUE(room_id,id), UNIQUE(room_id,kind,attempt),
 FOREIGN KEY(room_id) REFERENCES battle_room(id)
);
CREATE TABLE ballot (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL, phase_id BIGINT NOT NULL,
 participant_id BIGINT NOT NULL, submitted_at DATETIME(6) NOT NULL,
 nickname_snapshot VARCHAR(20) NOT NULL, payload JSON NOT NULL,
 UNIQUE(phase_id,participant_id),
 FOREIGN KEY(room_id,phase_id) REFERENCES room_phase(room_id,id),
 FOREIGN KEY(room_id,participant_id) REFERENCES participant(room_id,id)
);
CREATE TABLE room_game (
 room_id BIGINT PRIMARY KEY, game_type VARCHAR(20), candidates JSON NOT NULL,
 support_deadline DATETIME(6) NOT NULL, start_at DATETIME(6),
 play_deadline DATETIME(6), result JSON,
 FOREIGN KEY(room_id) REFERENCES battle_room(id)
);
CREATE TABLE game_player (
 room_id BIGINT NOT NULL, participant_id BIGINT NOT NULL, room_menu_id BIGINT NOT NULL,
 selected_at DATETIME(6) NOT NULL, ready_at DATETIME(6), counted_slot BOOLEAN NOT NULL DEFAULT FALSE,
 elapsed_ms INT CHECK(elapsed_ms BETWEEN 0 AND 10000), recorded_at DATETIME(6),
 PRIMARY KEY(room_id,participant_id),
 FOREIGN KEY(room_id) REFERENCES room_game(room_id),
 FOREIGN KEY(room_id,participant_id) REFERENCES participant(room_id,id),
 FOREIGN KEY(room_id,room_menu_id) REFERENCES room_menu(room_id,id)
);
CREATE TABLE room_decision (
 room_id BIGINT PRIMARY KEY, room_menu_id BIGINT NOT NULL,
 method VARCHAR(24) NOT NULL, decided_at DATETIME(6) NOT NULL,
 FOREIGN KEY(room_id,room_menu_id) REFERENCES room_menu(room_id,id)
);
~~~

삽입 순서는 방→참여자→방장 FK. 모임 소유자를 멤버로도 저장한다. 활성 멤버는 merged_into가 null인 참여자다. 가져오기에서 비활성 표는 보관하며 진행 중 집계는 활성 자리당 최근 표 한 건만 계산한다. 복수 게스트 연결이 계정에 합쳐져도 대표 자리로 정규화한다. 닉네임이 겹치면 화면에서 입장 번호로 구분한다. phase.candidates는 방 메뉴 ID 순서 배열, ballot.payload는 아래 API 입력의 정규형. phase.outcome은 당시 제출 수·고정 인원·후보별 집계·닉네임 스냅샷·다음 후보 ID. 게임 결과 JSON은 배정·응원수·추첨/점수 요약·공개 시각을 저장한다. 클라이언트 전달 DTO로 내부 데이터 노출을 제어한다.

## 8. 화면과 API

~~~text
홈        [오늘 뭐 빼?] [☰ 내 기록 / 미니게임 / English]
          [방 만들기] [초대 링크 또는 코드 입력] [이어서 하기]
생성·입장 [닉네임] [만들기 또는 입장]
대기      [방 제목] [참여 3명] [링크 복사] [참여자]
          방장 [방 설정 ▾ 제목·모임 목록·CSV] [1차 시작]
1차       [1/3 후보 모으기] [제출 2/4] [분류] [메뉴 카드]
          [다른 메뉴 추가] [선택 0~3] [확정 / 추천 없음]
2차       [2/3 싫은 메뉴 빼기] [제출 1/4] [필터] [메뉴별 이유]
          [공개 안내] [검토하고 확정 / 뺄 메뉴 없음]
3차       [3/3 최종 결정] [게임 / 다수결] [응원·준비·진행 상태]
결과      [최종 메뉴 또는 종료 이유] [결정 과정] [빠진 메뉴 보기]
          방장 [CSV 다운로드] [홈]
내 기록   [가져온 방 N개] [진행 중: 방장 표시] [지난 방] [내 메뉴 목록]
모임      [메뉴 20개] [새 방에 사용] [날짜·최종 메뉴] [교체 추천]
          소유자 [목록 수정] [초대 링크] [멤버 관리]
~~~

HTML GET /, /rooms/new, /join/{code}, /rooms/{code}, /signup, /login, /me/rooms, /me/lists, /groups/{id}, /group-invites/{token}, /games/standalone.html. POST /signup, /login, /logout은 MVC 폼. 게스트는 내 기록에서 로그인으로 이동, 모임 링크에서는 가입 후 원래 링크의 확인 화면으로 돌아온다. 링크 타깃은 서버의 내부 허용 경로만 사용한다.

REST JSON은 UTF-8이고 ID는 십진 문자열. R = /api/rooms/{code}, G = /api/groups/{id}. 모든 쓰기에 CSRF. 방 액션은 phaseId 또는 stateVersion을 받는다. 같은 단계의 여러 참여자가 동시에 낸 유효 표는 일반 상태 조회 버전이 바뀌었다는 이유로 거절하지 않는다. phaseId가 다른 늦은 요청은 거절. GET 결과에 개인 표 내부 JSON을 그대로 내보내지 않는다.

| 메서드·경로 | 입력·결과 |
|---|---|
| POST /api/rooms | nickname(계정은 기본 표시명), 201 방 상세와 Location |
| GET /api/rooms/active | 현재 게스트/계정의 진행 중 방 목록 |
| POST R/participants | nickname, 201 참여 생성 또는 기존 200 |
| GET R | 권한 있는 방 상태 및 역할, 제출 인원, serverTime 및 현재 단계 기한 |
| POST R/heartbeat, POST R/host-claims | 접속 시각 기록 204 / 조건 충족 시 새 방장 200 |
| PUT R/settings | 방장 LOBBY. title, groupId(nullable). 200 방 상세 |
| POST R/menu-imports | 방장 LOBBY. multipart file. 201 추가 결과 |
| DELETE R/menus/{id} | 방장 LOBBY에서 CSV 후보 제거, 204 |
| GET R/catalog?q=…&page=0 | 참여자. 기본+추가 후보 목록 및 이름 검색, 20건 검색 페이지 |
| POST R/start | 방장. LOBBY에서 멤버·후보 동결, 200 |
| POST R/phases/{id}/ballots | 현재 단계 표 확정, 201. 같은 내용 재시도는 기존 200, 변경은 409 |
| POST R/phases/{id}/close | 방장. confirm=true 및 1표 이상, 200 |
| POST R/suggestion-retries, POST R/end | 빈 제안 단계의 방장 재시작 또는 종료 |
| POST R/method | 방장. method MAJORITY 또는 GAME, 200 |
| POST R/game/support | menuId, 첫 응원, 201 |
| POST R/game/ladder-pick | 방장. slot(1부터), 200 |
| POST R/game/ready | 응원자. 준비 표시 200 |
| POST R/game/start-ready, POST R/game/fallback | 방장. 준비한 사람 시작 / 준비자 0명일 때 균등 룰렛 |
| POST R/game/records | 고정 플레이어. elapsedMs, 최초 기록 201 |
| GET R/result, GET R/result.csv | 참여자 결과 JSON / 방장 전용 CSV |
| GET /api/me/rooms, GET /api/groups | 계정 기록 / 참여 중인 모임 목록 |
| POST /api/groups, GET G | 개인 목록 생성 201 / 메뉴·요약 기록·추천 조회 |
| PUT G/menus | 소유자. menuIds 정확히 20개, 200 |
| POST G/invites | 소유자. 초대 토큰 발급/회전, 201 |
| POST /api/group-invites/accept | 로그인 계정. token. 201 또는 기존 200 |
| DELETE G/members/{userId} | 본인 탈퇴 또는 소유자 내보내기, 204. 소유자 탈퇴 제한 |

~~~json
{"code":"01ABCDEFGHJKMNPQ","state":"VETO","stateVersion":4,"serverTime":"2026-11-27T10:00:00Z","phaseId":"52","participantCount":4,"submittedCount":2,"self":{"host":true,"submitted":false},"members":[{"id":"8","nickname":"준","submitted":true}],"menus":[{"id":"90","name":"피자","category":"WESTERN"}]}
~~~

~~~json
{"menus":[{"menuId":"90"},{"customName":"비빔국수","category":"KOREAN"}]}
~~~

~~~json
{"vetoes":[{"menuId":"90","reason":"PREFERENCE"},{"menuId":"91","reason":"CANNOT_EAT"}]}
~~~

~~~json
{"menuId":"90"}
~~~

~~~json
{"state":"SKILL_PLAY","gameType":"FIVE_SECONDS","startAt":"2026-11-27T10:00:05Z","serverTime":"2026-11-27T10:00:01Z","self":{"canPlay":true,"hasRecord":false}}
~~~

~~~json
{"elapsedMs":4920}
~~~

~~~json
{"decision":{"menuId":"90","name":"피자","method":"MAJORITY_TIE_GAME","gameType":"FIVE_SECONDS"},"veto":{"survivors":[{"id":"90","name":"피자"},{"id":"92","name":"치킨"}],"excluded":[{"id":"91","name":"라멘","reasons":{"PREFERENCE":{"count":0,"nicknames":[]},"CANNOT_EAT":{"count":1,"nicknames":["준"]}}}]},"game":{"teams":[{"menuId":"90","avgErrorMs":80,"validCount":1,"players":[{"nickname":"민지","errorMs":80}]}]}}
~~~

400 invalid DTO, 타방 후보·중복·범위 초과. 401 인증 또는 참여 필요, 403 역할·CSRF, 404 무효 코드·토큰, 409 이미 시작·중복 확정·정원·상태 변경, 413 파일 초과, 415 지원 포맷 아님, 429 제한, 500 내부 오류. 오류 예시는 `{"error":{"code":"BALLOT_LOCKED","message":"이미 투표를 확정했어요.","fields":{},"requestId":"uuid"}}`. 별칭·이름은 서버에서 다시 검증. 제어문자 금지, 메뉴명 1–60자, 제목 2–40자, 닉네임 2–20자. 다수결·운 게임·팀 기록은 마감 전 득표/점수 대신 진행 상태만 공개한다.

## 9. CSV·보안·UI 운영

- CSV 업로드는 방장 대기실, 최대 64 KiB 및 누적 추가 36개를 기본값으로 한다. UTF-8 선택 BOM, RFC 4180, 헤더 `name,category`. 분류는 KOREAN, CHINESE, JAPANESE, WESTERN, OTHER. 후보 목록·파일 내부 중복, 문법·인코딩 오류를 행 번호와 함께 반환. 검증 후 방 잠금으로 상태와 한도를 재확인하고 한 번에 반영한다. 원본은 저장하지 않는다.
- 결과 CSV는 UTF-8 BOM, CRLF, attachment와 no-store. 컬럼 `menu_name,survives,preference_veto_count,cannot_eat_count,final_choice`. 2차 완료 후보의 순서대로 내보내고 결정 여부 표시. 2차 전 종료한 경우 헤더만 제공한다. 닉네임·개별 기록·제외 이유 설명은 담지 않는다. 사용자 텍스트가 선행 공백 뒤 =,+,-,@ 또는 탭·개행으로 시작하면 작은따옴표를 붙여 스프레드시트 수식 실행을 방지한다.
- Security 폼·Fetch·multipart의 CSRF, 개별 방과 목록의 Service 권한 검사. Safe text rendering, 파라미터 조회, 로그인 원인 일반화 및 rate limit. 로그인 실패는 IP+계정 5회/5분, 입장·생성은 IP 20회/분을 기본으로 제한. 세션 유휴 30분, 응답 no-store, no-referrer와 same-origin CSP. 로그에 requestId, 결과·처리시간을 남기고 토큰·쿠키·비밀번호·개별 표·건강 관련 선택·CSV 원문은 남기지 않는다.
- 기본 KO, 홈 메뉴에서만 명시적 EN 전환하고 같은 브라우저에 저장. Thymeleaf와 JS 문자열 사전으로 동일 언어 사용. 한국어 흐름을 검증한 뒤 영어 UI 전체(오류·입장·게임 포함) 및 대표 20개 번역을 제출에 포함. 사용자 입력·CSV 이름은 원문. 버튼 label, 키보드 조작, 상태 aria-live, reduced motion, 360px 화면, 진행 버튼 하단 고정. 일반 상태 3초, 게임 진행 1초 폴링. 요청 겹침 방지, 숨김 탭 일시 정지, 복귀 시 즉시 서버 상태 동기화.

## 10. Menu Data Builder

웹 CSV 업로드와 별도인 Java CLI를 만든다. 실제 이용 조건을 확인한 공개 음식 데이터 한 종을 선택한다. `sources.md`에 출처 링크, 제공자, 버전/수집일, 라이선스·재배포 조건, 사용 필드와 변환 규칙을 남긴다. 재배포 금지 원본은 ZIP에 넣지 않고 합성 fixture와 원천 재수집/변환 절차를 제공한다. 데이터 출처 미확정 상태에서 합성 자료를 외부 수집 성과로 보고하지 않는다.

### 실행 인터페이스와 처리 규칙

~~~bash
./gradlew :data-builder:installDist
./data-builder/build/install/data-builder/bin/data-builder \
  --input data/raw.csv --rules data/rules --output-dir build/menu-builder
./data-builder/build/install/data-builder/bin/data-builder \
  --input data/raw.csv --rules data/rules --output-dir build/menu-builder --apply
~~~

1. 문서화한 원천 필드를 중간 CSV `source_id,raw_name,category_hint`로 변환한다. 원천 포맷용 어댑터는 별도 명령 또는 CLI 입력 옵션으로 구현하며 재현 절차를 README에 포함한다. UTF-8 및 필수 헤더 검사. 20 MiB/100,000행까지 처리하고, 구문·인코딩 오류 및 중복 source_id는 실패로 처리한다. 의미 검증 실패는 행 단위 보류한다.
2. 원본을 읽어 NFKC, 앞뒤·반복 공백, Locale.ROOT 소문자화로 키 생성. `aliases.csv`의 기본키→정식명 매핑을 적용한다(돈까스, 돈가스 → 돈가스). 매핑은 한 단계이며 잘못된 규칙·중복 키·연쇄/순환 참조가 있는 규칙 파일은 실행 전에 거부한다. 별칭으로 명시한 표기만 합치고 ‘매운’ 같은 수식어 차이는 보존한다.
3. 카테고리 우선순위는 정식 키 기준 검토된 오버라이드, 원천 category_hint 매핑, 이름의 승인된 키워드 룰, OTHER다. 같은 단계의 상충 분류나 정식 키 그룹 내 복수 분류 충돌은 해당 그룹 전부 보류하며, OTHER 미분류도 보류해 검토 대상에 넣는다. 각 행에 어떤 규칙을 적용했는지 기록한다. 불확실한 유사 이름은 검토 후보로만 표시하거나 별칭 룰 수정으로 처리한다.
4. 정식 키로 그룹화하고 정식 표기 및 정규화된 대표명을 결정론적으로 고른다(별칭 표준 이름 우선, 없으면 source_id 사전순 첫 행). 정제 출력은 키 정렬. 카탈로그의 출처 참조에는 대표 source_id 및 데이터셋 키를 넣고, 전체 병합 이력은 리포트에서 보존한다. 성분 정보는 전부 UNKNOWN으로 생성한다. 이름·분류에서 성분을 추론하지 않으며 웹에는 알레르기 태그 판정 기능을 두지 않는다. 별칭 결과도 menu_alias에 동기화하되 대표 20개와 승인된 별칭은 보존한다.
5. 출력 `normalized.csv` 헤더 `canonical_key,name,category,allergen_status,allergen_tags,source_ref`. `review.csv`는 `source_id,raw_name,canonical_key,reason`. `report.json`에는 입력 해시·규칙 버전, 입력 수·유효 키 수·병합 행 수·보류 행 수, 규칙별 처리 수, 정식 키→원본 ID 목록, DB insert/update/unchanged 수를 담는다. 정상 정제에서 입력 행 수 = 출력 행 수 + 병합된 추가 행 수 + 보류 행 수. 차이를 실제 실행 리포트와 예시 5행으로 설명한다.
6. 기본은 파일만 출력. `--apply`는 미리 마이그레이션된 동일 MySQL에 환경 변수로 연결하고 단일 트랜잭션으로 canonical_key 기준 upsert. Builder가 관리하는 데이터셋 항목의 이름·분류·출처를 갱신하며 사람이 입력한 알레르기 값은 유지한다. 대표 20개와 키가 같으면 기존 대표 행을 유지하고 매칭 건수만 보고한다. 그 밖의 다른 데이터셋/수동 관리 키 충돌은 적용 트랜잭션을 중단한다. 기존 데이터를 통째로 지우지 않는다. 같은 입력으로 재실행해 추가/수정 0건을 확인한다. 적용 실패는 DB를 롤백하고 정제 파일과 실패 상태를 남긴다. 종료 0은 의도한 작업 성공(리뷰 행 자체는 정상), 2 입력/규칙 실패, 3 DB 적용 실패. 결과 보고서는 임시 파일에 쓴 뒤 이동한다.

## 11. 인수 테스트

| ID | 절차 및 합격 기준 |
|---|---|
| T01 | 게스트 생성·초대·최종 확정 후 로그인. 한 번만 자동 가져오기, 내 기록에서 개수 표시. 다른 기기에서 방장 조작 가능 |
| T02 | 로그인 전후 접근 분리, CSRF, 잘못된 초대와 종료 링크. 외부인에게 투표·결과·CSV 노출 없음 |
| T03 | 2명 미만 시작 금지, 최대 12명, 시작 후 새 입장 금지. 동일 게스트 재접속은 유효 |
| T04 | 120초 접속 끊김과 두 명의 동시 넘겨받기. 가장 빠른 활성 접속자만 승인, 기존 방장 복귀 시 일반 참여자 |
| T05 | 합집합·제안 상한·별칭·36개 최대 후보. 전원 빈 제안은 재시작 또는 종료 |
| T06 | 2차 무제한 및 이유 하나, 빈 표 유효, 마감 전 숨김. 생존 0/1/복수의 각 전이와 참가자 전용 닉네임 확인 |
| T07 | MySQL 두 연결에서 동시 마지막 확정/마감. 중복 저장과 이중 전이 없음. 미제출자는 다음 단계 참여 가능 |
| T08 | 계정·게스트 두 표 중 최근 표만 활성. 이미 마친 결과 불변. 현재 방장 매핑 및 합친 후 전원 자동 마감 |
| T09 | 24시간 유휴 종료. 방문·heartbeat·폴링으로 시각이 갱신되지 않고 진행 행동으로만 연장 |
| T10 | 다수결 단독 1위 자동 확정. 공동 1위만 응원. 게임 종류는 응원 마감 뒤 공개 |
| T11 | 3/1/0 응원으로 가중치 확인, 0응원 균등. 사다리 시간 경과·동시 클릭·재접속에도 한 결과 |
| T12 | 5초 현지 측정, 늦은 화면 관전, 서버 지연은 기록 오차에 미포함. 평균·한 팀·무기록·공동 1위 처리 및 공개 내용 확인 |
| T13 | 모임 초대 회전·가입 확인·탈퇴. 과거 요약 접근과 방 상세 차단, 대표 20개 유지·최근 5건 교체 추천 |
| T14 | UTF-8 CSV, 중복/과대/오류 롤백, 수식 안전 및 닉네임 미포함 |
| T15 | 파일로 4종 독립 게임 작동. 5초 메뉴별 차례와 동률. 한국어 기본·영어 유지 및 사용자 입력 원문 |
| T16 | Builder 별칭·분류·보류·카탈로그 적재·재실행 변경 0. 에러에서 DB 롤백 |
| T17 | 빈 MySQL 마이그레이션, 덤프 복원, 앱 재시작 후 시간 초과 복구, 모바일 키보드 사용, ZIP 단독 실행 |

## 12. 실행 및 제출

README에 Java 17, MySQL 버전, localhost 설정과 재현 명령을 실어둔다. 로컬 관리자에게 DB 생성 및 DB 전용 계정 권한 부여를 안내한다. 환경변수 DB_URL, DB_USERNAME, DB_PASSWORD를 사용한다. 테스트 DB는 격리하고 MySQL 통합 테스트를 실제로 실행한다.

~~~bash
mysql -u root -p -e "CREATE DATABASE menu_battle CHARACTER SET utf8mb4"
# menu_app 부여는 README의 로컬 권한 설정 단계 참고
# 제출 스냅샷으로 재현하는 경우에만 아래 복원 명령 실행
mysql -u menu_app -p menu_battle < db/menu_battle.sql
cd website-export
export DB_URL='jdbc:mysql://localhost:3306/menu_battle'
export DB_USERNAME='menu_app'
# DB_PASSWORD 설정 후 실행
./gradlew clean test :app:bootJar
./gradlew :app:bootRun
~~~

Flyway 초기화와 데모 시드 사용은 덤프 복원과 별도 경로로 안내한다. 접속 주소 http://localhost:8080, 참여자는 별도 브라우저 세션. 덤프는 Flyway 이력과 합성 데모만 포함한다. 평가 파일 하나로 압축한다.

~~~text
오늘뭐빼-기말프로젝트.zip
  README.md
  MENU_BATTLE_SPEC.md
  website-export/       Gradle Wrapper, app, data-builder, 마이그레이션
  db/menu_battle.sql
  presentation/오늘뭐빼.pptx
  standalone-games/
  evidence/             평가 대응·테스트·Builder 출처 및 실제 출력
~~~

PDF의 제출 기간은 2026-10-26~12-18. 실제 LMS 마감 시각·파일명은 공지 확인. 발표도 PPT 제출과 별개로 LMS 제출 후 교수님과 일정 협의. 실사용 데이터·자격증명은 ZIP 제외.

## 13. 발표 계획 · 9분 30초

| 시각 | 시연 및 설명 |
|---|---|
| 0:00–0:50 | 개발 이유·목적·핵심 기능 |
| 0:50–2:30 | 게스트 닉네임 방 생성, 링크 입장, CSV, 1차 제안 |
| 2:30–3:50 | 2차 확정·제외 이유와 참가자 공개, 결과 CSV |
| 3:50–5:10 | 3차 응원 후 게임 배정, 다수결 공동 1위 경로, 독립 파일 열기 |
| 5:10–6:20 | 로그인 가져오기와 기록, 모임 목록, 영어 UI |
| 6:20–7:40 | Builder 원본·변환·보류 리포트·DB 반영 |
| 7:40–9:30 | 3계층·트랜잭션·기기 내 타이머·인수 테스트 및 실제 적용 |

질의는 동시 마감의 잠금, 기기 지연과 타이머 분리, 게임 확률과 팀 평균, 공유 기록과 민감한 방 상세 권한, Builder와 업로드 차이를 중심으로 준비한다. 미리 준비한 테스트 방으로 결과 화면과 미니게임 4종을 재현하며 가짜 실제 지표를 제시하지 않는다.

## 14. 에이전트 작업 순서 및 완료 정의

1. **환경·DB** · 현재 저장소와 도구를 확인하고 Java/Gradle/MySQL 버전 고정, Flyway 빈 DB 부팅.
2. **게스트·방** · 게스트 신원, HTML 폼, 초대, heartbeat와 잠금. T02–T04 기본 통과.
3. **투표·계정** · 1·2차와 다수결, 결과, 가입·로그인·가져오기. T01·T05–T09.
4. **게임** · 서버 상태, 게임 4종과 독립 모드, 재접속·오류. T10–T12와 T15 게임.
5. **평가 기능** · CSV, 목록·추천, 영어, Builder. T13–T16 전체.
6. **제출 검증** · 실제 MySQL 경합과 덤프 복원, README 명령으로 ZIP 새 폴더 재현, PPT·증빙. T17.

단계마다 변경과 실제 실행 결과를 기록한다. 통과하지 않은 검증은 사유와 함께 남긴다. **완료**는 FR-01–08과 T01–T17, 기본 기준 증빙, 독립 게임 파일, 출처가 확인된 Builder 실측 출력, 복원 시험을 마친 ZIP과 10분 이내 PPT를 모두 갖춘 상태다.

팀 확인이 필요한 외부 조건은 음식 데이터셋·재배포 권한 및 LMS 정확한 마감 시각이다. 구현 기본값으로 정한 시간은 heartbeat 15초(접속 판단 45초), 5초 게임 예정 시각 여유 5초 및 기록 전송 여유 2초, 운 게임 애니메이션 4초다. 조작형 게임과 별개인 패 교환·음 맞추기는 확정된 4종 이후의 확장 후보로 둔다.
