# 오늘 뭐 빼? (Todaymeokkitlist)

친구들과 먹을 메뉴를 **후보 모으기 → 싫은 메뉴 빼기 → 최종 결정** 3단계로 정하는 웹 서비스.
2026-2학기 웹 프로그래밍 기말 프로젝트.

- 기획서: [docs/PLAN.md](docs/PLAN.md)
- 개발 명세서: [docs/MENU_BATTLE_SPEC.md](docs/MENU_BATTLE_SPEC.md)

## 기술 스택

Java 17 · Spring Boot 3.5 · Gradle 9.9.1 (Wrapper) · MySQL 8 · Flyway · Spring Data JPA · Thymeleaf ·
Spring Security · Bean Validation · JUnit 5 · 바닐라 JS(Fetch)

## 구조

```
app/                     웹 앱 (Spring Boot)
  src/main/java/com/todaymeokkit/
    config/              Security, Clock, requestId 로그 필터
    web/                 HTML 화면 컨트롤러 (Thymeleaf)
    api/                 REST 컨트롤러, 오류 응답 형식
    service/             권한·상태 전이·트랜잭션
    repository/          Spring Data JPA
    domain/              Entity, enum, 도메인 규칙
  src/main/resources/
    db/migration/        Flyway (V1 스키마, V2 대표 메뉴 20개)
    templates/           Thymeleaf 화면
    static/games/        독립 미니게임 (standalone.html, 서버 없이 file:// 로 동작)
    static/js/game-core.js  게임 계산·그리기 공용 코어 (방 화면과 독립 페이지가 같이 사용)
    messages*.properties 한국어(기본) / 영어
data-builder/            Menu Data Builder CLI (웹과 별도 프로그램, README 참고)
data/source/             공공데이터 원본 보관본 (gzip)
data/raw.csv             원본 → 중간 CSV (음식 행)
data/rules/              Builder 규칙 파일 (별칭·제외·분류)
data/output/             Builder 실제 실행 결과 (정제 데이터·검수 목록·리포트)
data/sources.md          데이터 출처·이용조건·매핑·처리 통계
docs/                    기획서 · 명세서
evidence/                평가 증빙 (테스트 기록, Builder 실제 출력)
```

## 로컬 실행

1. MySQL 8 에 DB와 전용 계정 만들기 (관리자 계정으로 한 번만)

```sql
CREATE DATABASE menu_battle CHARACTER SET utf8mb4;
CREATE USER 'menu_app'@'localhost' IDENTIFIED BY '비밀번호';
GRANT ALL PRIVILEGES ON menu_battle.* TO 'menu_app'@'localhost';
```

2. 제출용 덤프를 복원한다(권장: 음식 카탈로그·데모 데이터 포함): `mysql -u menu_app -p menu_battle < db/menu_battle.sql`
3. 환경변수 설정 후 실행 (Flyway가 남은 마이그레이션을 적용한다)

```bash
export DB_URL='jdbc:mysql://localhost:3306/menu_battle'
export DB_USERNAME='menu_app'
export DB_PASSWORD='비밀번호'
./gradlew :app:bootRun
```

Windows PowerShell 은 `$env:DB_PASSWORD='비밀번호'` 처럼 설정하고 `.\gradlew.bat :app:bootRun`.

음식 카탈로그는 기본으로 DB에서 읽는다(`app.catalog.source=db`). **빈 DB**로 시작하면 첫 기동은 Flyway만 적용하고
"DB에 음식 카탈로그가 없습니다" 안내와 함께 멈춘다. 그때 카탈로그를 반영하고 다시 실행한다
([data-builder/README.md](data-builder/README.md) "운영 DB 반영 절차"). DB 없이 화면만 고칠 때는 `APP_CATALOG_SOURCE=tsv`(개발 전용).

접속: http://localhost:8080 (기본 한국어, 상단 지구본(언어) 버튼으로 English로 바꾸면 같은 브라우저에 저장)

> 스키마의 CHECK 제약 때문에 MySQL **8.0.16 이상**이 필요합니다. 8.0.36에서 Flyway V1·V2 적용과 부팅을 확인했습니다.

## 공개 배포 (Railway)

공개 배포는 [docs/DEPLOY_RAILWAY.md](docs/DEPLOY_RAILWAY.md)를 따른다. `Dockerfile`, `railway.json`, `db/public-init.sql`은 배포에만 쓰이며
위의 로컬 실행(Eclipse/STS, `./gradlew :app:bootRun`, `db/menu_battle.sql`)에는 영향이 없다.
공개 DB에는 `db/public-init.sql`(스키마와 음식 카탈로그만, 계정·방 데이터 없음)을 넣고, 데모 계정이 든 `db/menu_battle.sql`은 넣지 않는다.

## 운영 메모

- **오류 ID**: 오류 화면과 API 오류(`error.requestId`)의 ID가 서버 로그 줄 앞 `[...]`과 같다. 문의를 받으면 그 ID로 로그를 찾는다.
- **요청 제한**: 방 만들기·입장은 IP당 1분 20회(명세 §9). 한 공유기(같은 공인 IP)로 여러 명이 동시에 시연할 때는
  `APP_RATELIMIT_CREATEJOINPERMINUTE=100`처럼 환경변수로 올릴 수 있다. 로그인 실패는 IP+아이디 5분 5회.
- **언어**: 기본 한국어, 홈 메뉴의 English로 바꾸면 같은 브라우저에 저장된다. 서버 메시지 번역은
  `app/src/main/resources/i18n/server-en.tsv`(한국어 원문 → 영어)에 있다.

## 독립 미니게임

서버 없이 `app/src/main/resources/static/games/standalone.html`을 브라우저로 바로 열면 된다.
(같은 폴더 구조의 `../css`, `../js`만 사용. 앱 실행 중에는 http://localhost:8080/games/standalone.html)

## 테스트 / 빌드

```bash
./gradlew test
./gradlew :app:bootJar
./gradlew :data-builder:installDist
```

### MySQL 통합 테스트 (T02–T04 등)

통합 테스트는 **실제 MySQL의 별도 테스트 DB**에서 돈다. 개발용 `menu_battle`과 섞이지 않게 `menu_battle_test`를 따로 만든다.
테스트는 매번 방 관련 데이터를 지우므로 **개발 DB 주소를 넣으면 안 된다.**

```sql
CREATE DATABASE menu_battle_test CHARACTER SET utf8mb4;
GRANT ALL PRIVILEGES ON menu_battle_test.* TO 'menu_app'@'localhost';
```

`TEST_DB_URL` 환경변수가 없으면 통합 테스트는 건너뛰고(skipped) 단위 테스트만 실행된다.

```bash
export TEST_DB_URL='jdbc:mysql://localhost:3306/menu_battle_test'
export TEST_DB_USERNAME='menu_app'
export TEST_DB_PASSWORD='비밀번호'
./gradlew test
```

Eclipse: `app` 우클릭 → `Run As → JUnit Test` 후 `Run Configurations… → JUnit → app → Environment`에 위 세 값을 추가.

## 진행 상황 (명세 §14 순서)

- [x] 0. 프로젝트 골격: Gradle 멀티모듈, 계층 패키지, Flyway 스키마, Security/CSRF, 오류 형식, i18n, Builder CLI 뼈대
- [x] 1. 환경·DB: 빈 MySQL 부팅, Entity 매핑(ddl-auto=validate 통과)
- [x] 2. 게스트·방: 게스트 토큰, 방 생성/입장, heartbeat, 방장 넘겨받기, 1차 시작 (T02–T04 통합 테스트)
- [x] 3. 투표·계정: 1·2차, 다수결, 결과, 24시간 유휴 종료, 가입·로그인·게스트 기록 가져오기, 내 기록 (T01, T05–T09)
- [x] 4. 게임: 룰렛·자동 핀볼·사다리타기·5초 맞추기 + 독립 모드 (T10–T12, T15 게임)
- [x] 5. 평가 기능 (T13–T16)
  - [x] CSV 후보 업로드·결과 CSV 다운로드 (T14)
  - [x] 메뉴 목록·모임: 대표 20개, 초대 링크 회전(발급 후 24시간 유효), 가입·탈퇴, 공동 요약, 교체 추천, 대기실 목록 선택 (T13)
  - [x] Menu Data Builder: 식약처 통합식품영양성분정보 354,831행 → 메뉴 723개, MySQL 반영·재실행 변경 0 (T16) — [data-builder/README.md](data-builder/README.md), [data/sources.md](data/sources.md)
  - [x] 영어 UI 최종 점검: 서버 오류·폼·CSV 행 오류까지 번역(i18n/server-en.tsv), 독립 게임도 앱 언어를 따름
  - [x] 보안 마무리: 방 만들기·입장 IP당 1분 20회 제한, 없는 경로는 404 오류 화면(오류 ID), 로그에 초대 토큰 가림
- [x] 6. 제출 검증 (T17): 데모 데이터(`--app.demo-seed=true`), DB 덤프 [db/menu_battle.sql](db/menu_battle.sql), 제출 ZIP(`./gradlew packageSubmission`), 발표 자료 [presentation/](presentation/), 증빙 [evidence/](evidence/) — 평가 대응표·테스트 결과(424개 통과)·검증 기록·화면 캡처

### 음식 사진 수집
`data/food-photo-mapping.csv`는 기존 카탈로그/기본 메뉴와 대조한 초안입니다. 사진은 권리 확인 후 `app/src/main/resources/static/images/menus/`에 CSV의 photo_file 이름(한글 이름 그대로, WebP)으로 저장하세요. photo_source/photo_license를 기록하세요. 음식 특징은 일반 경향이며 식이 안전 정보가 아닙니다. 미확보 사진은 화면에 '사진 준비 중'으로 표시됩니다.

### 1차 UX 개선본 실행 주의 (feature/ux-redesign)
원본과 별도 MySQL 스키마를 사용하세요. 기존 DB 덤프 및 발표 자료는 원본 기준입니다. Flyway가 V1~V3를 순서대로 적용합니다. Java 17 또는 기존 Gradle 설정을 사용하며, 의존성 설치 환경에서 실행:

```sh
export DB_URL='jdbc:mysql://localhost:3306/menu_battle_ux'
export DB_USERNAME='menu_app'
# DB_PASSWORD는 자신이 설정한 테스트 DB 비밀번호(코드에 저장하지 않음)
./gradlew :app:bootRun
```

브라우저 http://localhost:8080 에서 새 방 생성 및 초대 링크로 다른 세션 입장. 카탈로그 전체를 쓰려면 기존 data-builder/README.md의 별도 적재 절차를 따릅니다. 독립 게임은 `app/src/main/resources/static/games/standalone.html` 파일을 직접 열면 됩니다.

실측: 직접 javac/JUnit 비DB 26개 성공, JS 구문 검사 성공. 현재 환경에서 Gradle/MySQL 통합·브라우저 실사용 검증은 미수행입니다. 다음 재개 지점 및 권한/DB 검증은 docs/PROJECT_STATE.md, 실제 근거는 docs/TEST_EVIDENCE.md를 참고하세요.
