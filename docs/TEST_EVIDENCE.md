# TEST_EVIDENCE — 실행 증거 및 미검증 목록

- 버전: 0.3 / 2026-12-10
- 대상: 고정 Todaymeokkitlist-main.zip, SHA-256 727c77765c9aae794b95e840d0c592634fba7d4dca1fe75ec506c90d8c020b42
- 범위: 기존 기록 통합 및 CS-R01/R02 국소 실행 추가. 전체 앱·DB·브라우저 독립 실행, 학생 설명, 원격 일치 미검증. 기존 저장소 보고서는 M(문서)이며 독립 실행 R이 아니다.

## 기존 증거
- M: evidence/테스트결과.md, 2026-12-08, MySQL 8.0 격리 DB, clean test, 102개 실패 0 건너뜀 0 보고.
- M: evidence/검증기록.md, Linux JDK21(타깃17), MySQL8.0, Chromium, 제출 ZIP 복원/기동/독립 게임 보고. 덤프 726 메뉴 보고. 현재 Mac 및 최종 수정본 재실행 아님.
- R(사용자 기존 기록): PROJECT_STATE §M0 및 UX_EVALUATION_LOG v1.0 대표 체험. 신규 독립 실행 없음.

## SPEC §11 인수 시험 계획
| ID | 기대 결과(명세) | 이번 독립 실행 | 다음 행동 |
|---|---|---|---|
| T01 | 게스트 생성·초대·최종 확정 후 로그인. 한 번만 자동 가져오기, 내 기록에서 개수 표시. 다른 기기에서 방장 조작 가능 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T02 | 로그인 전후 접근 분리, CSRF, 잘못된 초대와 종료 링크. 외부인에게 투표·결과·CSV 노출 없음 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T03 | 2명 미만 시작 금지, 최대 12명, 시작 후 새 입장 금지. 동일 게스트 재접속은 유효 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T04 | 120초 접속 끊김과 두 명의 동시 넘겨받기. 가장 빠른 활성 접속자만 승인, 기존 방장 복귀 시 일반 참여자 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T05 | 합집합·제안 상한·별칭·36개 최대 후보. 전원 빈 제안은 재시작 또는 종료 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T06 | 2차 무제한 및 이유 하나, 빈 표 유효, 마감 전 숨김. 생존 0/1/복수의 각 전이와 참가자 전용 닉네임 확인 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T07 | MySQL 두 연결에서 동시 마지막 확정/마감. 중복 저장과 이중 전이 없음. 미제출자는 다음 단계 참여 가능 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T08 | 계정·게스트 두 표 중 최근 표만 활성. 이미 마친 결과 불변. 현재 방장 매핑 및 합친 후 전원 자동 마감 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T09 | 24시간 유휴 종료. 방문·heartbeat·폴링으로 시각이 갱신되지 않고 진행 행동으로만 연장 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T10 | 다수결 단독 1위 자동 확정. 공동 1위만 응원. 게임 종류는 응원 마감 뒤 공개 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T11 | 3/1/0 응원으로 가중치 확인, 0응원 균등. 사다리 시간 경과·동시 클릭·재접속에도 한 결과 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T12 | 5초 현지 측정, 늦은 화면 관전, 서버 지연은 기록 오차에 미포함. 평균·한 팀·무기록·공동 1위 처리 및 공개 내용 확인 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T13 | 모임 초대 회전·가입 확인·탈퇴. 과거 요약 접근과 방 상세 차단, 대표 20개 유지·최근 5건 교체 추천 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T14 | UTF-8 CSV, 중복/과대/오류 롤백, 수식 안전 및 닉네임 미포함 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T15 | 파일로 4종 독립 게임 작동. 5초 메뉴별 차례와 동률. 한국어 기본·영어 유지 및 사용자 입력 원문 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T16 | Builder 별칭·분류·보류·카탈로그 적재·재실행 변경 0. 에러에서 DB 롤백 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |
| T17 | 빈 MySQL 마이그레이션, 덤프 복원, 앱 재시작 후 시간 초과 복구, 모바일 키보드 사용, ZIP 단독 실행 | 미확인 | 해당 테스트 및 실제 브라우저/DB 경계 재현, 전후 상태와 로그 기록 |

실행 전 별도 테스트 DB 사용 및 백업 확인. 현재 로컬 Eclipse/MySQL 실행 필요 시 사용자에게 요청. 보안·동시성·제출 복원 우선 확인. 기존 보고서의 통과를 이번 통과로 복사하지 않는다.

## M3 보완 검수 4 — 추가 국소 실행 증거 (2026-12-10)

### CS-R01 / CS13 — UTF-8 오류 행 번호

- 대상 고정 ZIP의 `app/src/main/java/com/todaymeokkit/service/CsvSupport.java:28~59` 원본. OpenJDK 21.0.12, `javac --release 17`로 원본 클래스와 독립 Probe를 임시 폴더에 컴파일. DB/서버 미사용.
- 입력 및 재현: 아래 원본 클래스 직접 호출. 정상 문자열은 45 bytes, 정상 디코딩 일치. 끝에 잘못된 바이트 FF를 붙인 경우의 결과를 확인.

```java
String s = "name,category\n가나다,KOREAN\n김밥,KOREAN\n";
byte[] good = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
byte[] bad = java.util.Arrays.copyOf(good, good.length + 1);
bad[good.length] = (byte) 255;
System.out.println(CsvSupport.decodeUtf8(good).equals(s));
try { CsvSupport.decodeUtf8(bad); }
catch (CsvSupport.CsvSyntaxException e) { System.out.println(e.line()); }
```

- 기대: 정상 true, 잘못된 바이트 offset 45, 오류 4행. 실제 출력: `good bytes=45, decoded matches=true`, `expected line=4 actual=3`, 별도 표준 decoder 입력 위치 확인 `decoder offset=45`. **오류 행 안내 실패, 파일 거부 성공.** 원인 및 대안은 CODE_STYLE_EVALUATION_RESULT §3 A4. 실제 앱 업로드 응답/롤백/T14 전체는 미확인. 수정 없음.

### CS-R02 / CS16 — 검색 지운 뒤 오래된 응답 렌더

- 대상 `app/src/main/resources/static/js/room.js:307~341` 원본 addMenuBox 함수. Node v22.16.0, 함수 본문을 그대로 추출하여 `el/button/t/Api.get/setTimeout/clearTimeout`을 모의 객체와 제어 가능한 Promise로 제공. 브라우저 렌더링·실제 서버는 미사용.
- 입력: pizza 입력, debounce 콜백 실행(요청 보류) → 빈 값 입력 및 다음 콜백 실행 → 이전 요청에 items 1개(name pizza, category WESTERN, inRoom true, roomMenuId '1', exactMatch true) 반환 → 이전 비동기 함수 완료.
- 기대: 입력이 비었으므로 결과 0개. 실제 출력: `search input empty: true rendered results: 1`. **비동기 상태 불일치 재현.** 원인 및 대안은 CODE_STYLE_EVALUATION_RESULT §3 A5. 모의 환경의 국소 결과, 브라우저에서 같은 타이밍 재검증 필요. 수정 없음.

두 실행의 상세 입력·결과는 위 기록에 보존하며 임시 실행 파일은 제출 산출물에 포함하지 않는다. 기존 T01~17 전수 판정은 변경하지 않는다. 특히 기존 저장소의 102개 통과 보고는 M 증거로 유지. M6 변경 전 기준 테스트와 M7 통합 회귀 필요.

| 버전 | 날짜 | 변경 |
|---|---|---|
| 0.2 | 2026-12-10 | 원본 Java CSV 행 번호 및 원본 JS 검색 경쟁 국소 재현 기록 추가. 전체 실행 판정은 유지. |

| 0.3 | 2026-12-10 | 현재 상태 v3.1과 일치하도록 버전 갱신; Java 및 JS 국소 재현의 구체 입력·결과와 대표 정적 판정 보강 |

## 선행 v0.2 실행 이력 복원 (R-CS-01, 동일 CSV 원인)

이전 검수의 임시 Probe.java 및 컴파일 산출물을 발견하여 다시 실행했다. 세 정상 prefix 모두 원문 일치 true, 각 끝에 0xFF를 추가하면 기대 3행 대신 각각 1/2/2행으로 안내하며 거부한다. 입력은 `한\n글\n`, `한\n글글\n`, `name,category\n한식,KOREAN\n`. 재현 방식은 CS-R01과 동일하며 각 입력의 UTF-8 바이트 뒤 FF 한 바이트를 추가한다. 현재 두 재현 항목 중 CSV 오류는 동일 원인으로 집계한다. T14 전체 통과 아님.

### 2026-12-10 1차 구현 실측
- JDK 17, 로컬 캐시 의존 jar를 사용한 직접 javac: app 및 data-builder 전체 main/test 소스 컴파일 통과. Gradle 자체 실행은 기본 캐시 쓰기 제한, 임시 캐시로 재시도 후 소켓 FileLockContentionHandler 권한 거부. 일반 Gradle 빌드 성공으로 해석하지 않음.
- JUnit Platform 직접 실행(데이터베이스 불필요한 11개 테스트 클래스): 26개 발견, 26개 시작, 26개 성공, 0개 실패. FoodFeaturesTest 2개, PreferenceTallyTest 3개, 기존 TextRules/RoomCode/MenuKeys/ServerText/RequestIdFilter 및 Builder Adapter/Rules/Cli/Pipeline 포함.
- node --check: api.js, home.js, room.js, group.js, standalone.js, game-core.js 통과. git diff --check 통과.
- 사진 목록: 103개 안정 키, 기존 기본 seed 또는 Builder normalized.csv와 일치. 실제 사진 미수집, 번역/특징/세부 계열 검수 전. 음식 안전 정보 UNKNOWN. 추천 후보/DB 적재 및 SQL migration 실측 미확인.
- Figma: 기존 3 페이지 유지, 새 페이지 2105:4에 대표 모바일/PC 및 추가 모바일 상태 총 14 프레임 생성. 메뉴 선택 프레임 캡처 확인 후 카드 이름 잘림 수정 및 재캡처 확인. 다른 화면 전체 시각 시험 및 실제 코드 픽셀 비교 미수행.
- 독립 게임: 상대 경로와 packageSubmission 포함 경로 유지, JS 문법 통과. file:// 실사용 브라우저는 환경 정책에서 URL 접근 거부. 오프라인 실제 입력/게임 결과 미확인.
- 미수행: 격리 MySQL에서 Flyway V3/전체 회귀, 사용자 세션 2~12명, 마감 경쟁, 권한/CSV/로그인 복귀, 모바일/PC 실측, Builder DB 적용/멱등성, 덤프 및 제출 ZIP 재생성, 학생 코드 설명. 기존 102개 결과는 원본 기준; 현재 결과로 재사용하지 않음.
