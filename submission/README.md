# 오늘 뭐 빼? — 2026-2학기 웹 프로그래밍 기말 프로젝트 제출본

친구들과 먹을 메뉴를 **후보 모으기(1차) → 싫은 메뉴 빼기(2차) → 계열 집계로 결정** 순서로 정하는 웹 서비스입니다.
동점이면 방식 투표(다시 투표·랜덤 룰렛·마치기)로, 모든 메뉴가 빠지면 이유를 물어 재추천합니다.
로그인 없이 닉네임만으로 방을 만들고 링크로 초대할 수 있고, 계정이 있으면 기록과 메뉴 목록(모임)을 이어서 씁니다.

## 이 ZIP의 구성

| 경로 | 내용 |
|---|---|
| `README.md` | 이 문서 (실행 방법) |
| `MENU_BATTLE_SPEC.md` | 개발 명세서 |
| `website-export/` | 전체 소스: Gradle Wrapper, `app`(웹), `data-builder`(데이터 생성 프로그램), Flyway 마이그레이션, Builder 원본·규칙·결과 |
| `db/menu_battle.sql` | MySQL 덤프: Flyway 이력 + **음식 카탈로그 v0.3.1**(활성 메뉴 223개·계열 135개·특징·이유) + 기록 보존용 비활성 공공데이터 메뉴 616개 + **합성 데모 데이터** |
| `presentation/` | 10분 이내 발표 자료 (PPT) |
| `standalone-games/` | 서버 없이 여는 독립 미니게임 (`games/standalone.html`) |
| `evidence/` | 평가 대응표, 검증 기록, 테스트 결과, 화면 캡처, Builder 출처·실행 결과 |

## 필요한 것

- **Java 17 이상** (JDK)
- **MySQL 8.0.16 이상** (CHECK 제약 사용, 8.0.36·8.0.42에서 확인)
- 인터넷 연결 (처음 빌드할 때 Gradle·라이브러리 다운로드)

## 실행 방법 A — 덤프로 바로 실행 (권장, 데모 데이터 포함)

1) MySQL 관리자 계정으로 DB와 전용 계정을 만든다.

```sql
CREATE DATABASE menu_battle CHARACTER SET utf8mb4;
CREATE USER 'menu_app'@'localhost' IDENTIFIED BY '비밀번호';
GRANT ALL PRIVILEGES ON menu_battle.* TO 'menu_app'@'localhost';
```

2) 덤프를 복원한다. (ZIP을 푼 폴더에서)

```bash
mysql -u menu_app -p menu_battle < db/menu_battle.sql
```

3) 환경변수를 정하고 실행한다.

```bash
cd website-export
export DB_URL='jdbc:mysql://localhost:3306/menu_battle'
export DB_USERNAME='menu_app'
export DB_PASSWORD='비밀번호'
./gradlew :app:bootRun
```

Windows(PowerShell)는 `$env:DB_URL='jdbc:mysql://localhost:3306/menu_battle'`처럼 정하고 `.\gradlew.bat :app:bootRun`.
Eclipse(Spring Tools)는 `website-export`를 Import → Gradle → Existing Gradle Project로 연 뒤
`app/src/main/java/com/todaymeokkit/TodayMeokkitApplication.java` → Run As → Spring Boot App,
Run Configurations → Environment에 위 세 값을 넣는다. (Workspace 인코딩은 UTF-8)

4) 브라우저로 **http://localhost:8080**. 참여자 역할은 **다른 브라우저 세션**(시크릿 창·다른 브라우저)으로 연다.

### 데모 계정 (덤프·데모 시드에만 있는 합성 데이터)

| 아이디 | 표시 이름 | 비밀번호 | 내용 |
|---|---|---|---|
| `demo1` | 민지 | `demo-pass-2026` | '동아리용' 메뉴 목록 소유자, 끝난 방 5개 |
| `demo2` | 준호 | `demo-pass-2026` | 목록 멤버 |
| `demo3` | 수아 | `demo-pass-2026` | 목록 멤버 |

`demo1`로 로그인 → **내 기록**(지난 방 5개) → **내 메뉴 목록 → 동아리용**(날짜별 최종 메뉴, 교체 추천 '마라샹궈 · 방 2개').
새 방은 로그인 없이 홈의 **방 만들기**로 바로 시연한다.

## 실행 방법 B — 빈 DB에서 시작 (덤프 없이)

1) 위 1)처럼 빈 DB와 계정을 만든다.
2) `./gradlew :app:bootRun` → Flyway가 테이블과 대표 메뉴 20개를 만들고, 음식 카탈로그가 아직 없어서 안내 메시지와 함께 멈춘다.
3) 음식 카탈로그를 반영한다(Menu Data Builder, 같은 환경변수 사용):

```bash
./gradlew :data-builder:installDist
./data-builder/build/install/data-builder/bin/data-builder catalog --catalog data/catalog --output-dir build/catalog --apply
```

4) 다시 `./gradlew :app:bootRun` (로그: "DB에서 메뉴 223개를 읽었습니다").
5) (선택) 데모 데이터: `./gradlew :app:bootRun --args='--app.demo-seed=true'` (데모 계정이 이미 있으면 건너뜀)
6) (선택) 공공데이터 정제 과정 재현: `data-builder --input data/raw.csv --rules data/rules --output-dir build/menu-builder --apply`
   (카탈로그 반영 뒤에는 새로 넣는 공공데이터 메뉴가 비활성으로 들어가 카탈로그를 흐트러뜨리지 않는다) → `website-export/data-builder/README.md`

## 독립 미니게임 (서버 불필요)

`standalone-games/games/standalone.html`을 브라우저로 연다. 룰렛·자동 핀볼·사다리타기·5초 맞추기, 한국어/영어.

## 테스트

```bash
cd website-export
./gradlew test
```

MySQL 통합 테스트는 **별도 테스트 DB**에서 돈다(매번 데이터를 지우므로 운영 DB를 쓰지 않는다).

```sql
CREATE DATABASE menu_battle_test CHARACTER SET utf8mb4;
GRANT ALL PRIVILEGES ON menu_battle_test.* TO 'menu_app'@'localhost';
```

```bash
export TEST_DB_URL='jdbc:mysql://localhost:3306/menu_battle_test'
export TEST_DB_USERNAME='menu_app'
export TEST_DB_PASSWORD='비밀번호'
./gradlew test
```

`TEST_DB_URL`이 없으면 통합 테스트는 건너뛰고 단위 테스트만 실행한다. 제출 전 결과: `evidence/테스트결과.md` (424개 통과).

## 참고

- 기본 언어 한국어, 상단 **English**로 전환(같은 브라우저에 저장)
- 방 만들기·입장은 IP당 1분 20회 제한(명세 §9). 같은 공유기로 여러 명이 시연하면 `APP_RATELIMIT_CREATEJOINPERMINUTE=100`
- 오류 화면의 **오류 ID**는 서버 로그 줄 앞 `[...]`과 같다
- 덤프에는 실사용 데이터·자격증명이 없다(합성 데모 계정과 공공데이터 가공 결과만)
- 소스 저장소: https://github.com/yuri473/Todaymeokkitlist
