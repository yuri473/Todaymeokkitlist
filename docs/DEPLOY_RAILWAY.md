# Railway 공개 배포 안내

기존 Spring Boot + Thymeleaf + MySQL 구조와 URL을 그대로 둔 채 Railway에 올리는 방법이다.
로컬 실행(Eclipse/STS, `./gradlew :app:bootRun`)과 제출용 덤프(`db/menu_battle.sql`)는 바뀌지 않는다.

목표 주소: `https://todaymeokkitlist.up.railway.app` (이미 쓰이면 `todaymeokkitlist-app.up.railway.app` 등)

## 1. 저장소에 있는 배포 파일

| 파일 | 하는 일 | 로컬 실행 영향 |
|---|---|---|
| `Dockerfile` | 1단계: JDK 17로 `./gradlew :app:bootJar -x test`(테스트는 MySQL이 필요해 로컬·PR에서 돌림). 2단계: JRE 17, 루트가 아닌 사용자, 메모리 비율 75% | 없음 (Gradle·Eclipse는 읽지 않음) |
| `.dockerignore` | 이미지 빌드에 필요한 소스·카탈로그만 보낸다. `.env`, 빌드 산출물, 평가 자료, DB 덤프는 넣지 않는다 | 없음 |
| `railway.json` | Dockerfile 빌드, 레플리카 1, 잠자기 끔, 헬스체크 `/api/rooms/_ping`, 실패 시 재시작 | 없음 |
| `db/public-init.sql` | 공개 DB 초기화용. 스키마(Flyway V1~V11)와 음식 카탈로그만 있다. 계정·방·모임·투표 데이터 0행 | 없음 (로컬은 계속 `db/menu_battle.sql`) |
| `db/build-public-init.sh` | 위 파일을 다시 만드는 스크립트. 빈 격리 DB → Flyway → 카탈로그 반영 → 사용자 데이터 0행 확인 → 덤프 | 없음 |

앱 설정은 이미 환경변수를 읽는다: `PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_RATELIMIT_CREATEJOINPERMINUTE`,
선택 `NAVER_CLIENT_ID`·`NAVER_CLIENT_SECRET`. HTTPS 프록시 뒤 인식(`server.forward-headers-strategy: framework`)도 이미 켜져 있다.
초대 링크는 모두 브라우저 주소(`location.origin`)로 만들어 배포 주소에서 그대로 맞다.

## 2. 꼭 지킬 운영 조건

- **앱은 1대만 (레플리카 1).** 메뉴 배틀 방, 로그인 세션, 요청 제한 기록이 서버 메모리에 있다. 2대 이상이면 같은 초대 링크로 들어온 사람이 다른 서버에 붙어 방을 못 찾는다.
- **잠자기(Serverless) 끄기** — 앱과 MySQL 모두. 잠들면 진행 중인 배틀과 로그인이 사라지고 MySQL이 깨어나지 않는 사례가 있다.
- **재배포하면 진행 중인 메뉴 배틀과 로그인 세션이 끊긴다.** 시연·평가 중에는 main에 푸시하지 않는다. 메뉴 정하기 방·계정·모임·기록은 DB라 남는다.
- **`app.demo-seed`를 켜지 않는다.** 데모 계정(demo1~3)의 비밀번호가 저장소에 공개돼 있어 공개 주소에서는 누구나 로그인할 수 있다.

## 3. 직접 해야 하는 단계 (순서대로)

### 3-1. Railway 계정과 요금
1. https://railway.com 에서 **GitHub로 로그인**(이정경 계정)한다.
2. 워크스페이스 설정 → Plans에서 **Hobby**(월 $5, 사용량 $5 포함)를 고르고 결제 카드를 등록한다.
3. 워크스페이스 설정 → Usage에서 **사용 한도(Hard limit)를 $15** 정도로 건다. 한도에 닿으면 서비스가 멈추고 추가 청구는 없다.

예상: 앱 약 0.5GB + MySQL 약 0.4GB 상시 → 기본료 포함 월 $10~12. 가입 시 요금표를 한 번 더 확인한다.

### 3-2. GitHub 저장소 연결 (둘 중 하나)
- **A. 이정경 Fork로 배포 (권장, 팀 권한 불필요):** GitHub의 `LEEJungGyeong/Todaymeokkitlist`에서 **Sync fork**로 원본 main을 받아 온다. Railway가 GitHub 앱 설치를 물으면 이 Fork 저장소만 허용한다. 원본 main이 바뀌면 다시 Sync fork 해야 배포에 반영된다.
- **B. 원본 저장소로 배포:** 원본 `yuri473/Todaymeokkitlist`의 소유자(유리)가 Railway GitHub 앱 설치를 허용해야 한다.

### 3-3. 프로젝트와 MySQL 만들기 (앱보다 먼저)
1. Railway 대시보드 → **New Project → Empty Project**.
2. 프로젝트 안에서 **Create → Database → MySQL**. 서비스 이름은 **`MySQL`** 그대로 둔다(아래 변수 참조에 쓰인다).
3. MySQL 서비스 → Settings → Source의 이미지를 **`mysql:8.4`** 로 바꾼다(템플릿 기본이 9.x일 수 있다. 앱의 Flyway는 8.x 기준이며 8.4.13에서 검증했다).
4. MySQL 서비스 → Settings에서 **Serverless(잠자기)가 꺼져 있는지** 확인한다.

### 3-4. 공개 DB 초기화 (한 번만)
1. MySQL 서비스 → Settings → Networking → **TCP Proxy** 를 켜면 `xxxx.proxy.rlwy.net:포트`가 나온다.
2. MySQL 서비스 → Variables에서 `MYSQLUSER`(보통 `root`), `MYSQLPASSWORD`, `MYSQLDATABASE`(보통 `railway`)를 확인한다. 값은 채팅·문서·커밋에 적지 않는다.
3. 저장소 루트에서(맥 터미널, 설치된 MySQL 8 클라이언트):
   ```bash
   mysql -h xxxx.proxy.rlwy.net -P 포트 -u root -p --default-character-set=utf8mb4 railway < db/public-init.sql
   ```
   (비밀번호는 프롬프트에 붙여 넣는다)
4. 확인: `mysql ... -e "SELECT COUNT(*) FROM railway.menu; SELECT COUNT(*) FROM railway.app_user;"` → `223`, `0`.
5. 다 넣었으면 **TCP Proxy를 끈다**(DB를 인터넷에 열어 두지 않는다).

주의: `public-init.sql`은 표를 지우고 다시 만든다. **사용자가 생긴 뒤에는 다시 넣지 않는다.**

### 3-5. 앱 서비스 만들기
1. 같은 프로젝트에서 **Create → GitHub Repo** → 3-2에서 고른 저장소, 브랜치 **main**.
2. 서비스 이름을 **`todaymeokkitlist`** 로 바꾼다.
3. 앱 서비스 → Variables → **Raw Editor**에 아래를 붙여 넣는다(`${{MySQL.…}}`는 Railway가 MySQL 서비스 값으로 바꿔 준다. 비밀번호를 직접 적지 않는다):
   ```
   DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC
   DB_USERNAME=${{MySQL.MYSQLUSER}}
   DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
   APP_RATELIMIT_CREATEJOINPERMINUTE=200
   ```
   - `allowPublicKeyRetrieval=true&useSSL=false`: Railway 내부망(`*.railway.internal`)에서 MySQL 8 기본 인증으로 접속하기 위한 값이다. 외부에는 열리지 않는다.
   - 요청 제한 200: 강의실처럼 같은 공인 IP에서 여러 명이 방을 만들고 들어올 때 막히지 않게 한다(기본 20).
   - 선택: 메뉴 배틀 사진 검색을 쓰려면 `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET`. 없으면 사진 검색만 꺼지고 고정 사진은 보인다.
4. 저장하면 빌드가 시작된다. `railway.json`이 Dockerfile 빌드, 레플리카 1, 잠자기 끔, 헬스체크를 지정한다. Settings에서 같은 값인지 확인한다.
5. 배포 로그에 `Schema `railway` is up to date`(또는 새 마이그레이션 적용)와 `Started TodayMeokkitApplication`이 보이면 성공이다.
   `Flyway upgrade recommended: MySQL 8.4 …` 경고는 알려진 경고이며 검증에서 문제없었다.

### 3-6. 주소 정하기
1. 앱 서비스 → Settings → Networking → Public Networking → **Generate Domain**.
2. 만들어진 주소 옆 편집에서 이름을 **`todaymeokkitlist`** 로 바꿔 `todaymeokkitlist.up.railway.app`을 만든다. 이미 쓰이면 `todaymeokkitlist-app` 등.
3. 대상 포트는 앱이 듣는 `PORT`로 자동 설정된다.

### 3-7. 배포 후 직접 확인
- [ ] `https://todaymeokkitlist.up.railway.app/` 홈, `/duels`, `/login`, `/signup`이 열린다
- [ ] 휴대폰 2~3대(다른 통신망 포함)에서 **메뉴 정하기 방** 초대 링크(`/join/{code}`)로 같은 방에 들어가 끝까지 진행된다
- [ ] 같은 방식으로 **메뉴 배틀** 초대 링크(`/duels/{code}`)로 같은 배틀방에 들어가 한 판 끝난다
- [ ] 회원가입 → 로그인 → 내 기록 → 모임 만들기·초대 링크가 동작한다
- [ ] 음식 사진이 보인다
- [ ] 영어 전환이 된다

## 4. 운영 메모
- **업데이트:** 배포 대상 브랜치(main)에 푸시하면 자동 재배포된다(Fork 배포면 Sync fork 후). 재배포 중 1~2분, 진행 중인 배틀은 끊긴다.
- **되돌리기:** 앱 서비스 → Deployments에서 이전 배포의 **Redeploy**.
- **로그:** 오류 화면의 오류 ID가 로그 줄 앞 `[...]`와 같다. Deployments → View logs에서 검색한다.
- **중지:** 평가가 끝나면 프로젝트 Settings에서 서비스를 지우거나 프로젝트를 삭제한다(볼륨 포함 과금 종료).
- **공개 DB 다시 만들기(새 마이그레이션 추가 후 처음부터 시작할 때만):** 로컬 MySQL에서
  `DB_USERNAME=menu_app DB_PASSWORD=... ADMIN_USER=root ADMIN_PASSWORD=... db/build-public-init.sh`.
  평소에는 필요 없다. 운영 중인 Railway DB에는 앱이 기동할 때 Flyway가 새 마이그레이션만 적용한다.

## 5. 검증 기록 (2026-12-17, 클라우드 개발 환경)

| 항목 | 결과 |
|---|---|
| `db/build-public-init.sh` | Flyway V11, 메뉴 223개, 카탈로그 재실행 변경 0, 사용자 데이터 표 전부 0행 |
| 초기화 순서 (가) SQL 먼저 → 앱 기동 | `Schema … is up to date`, 기동 성공, 주요 화면 200 |
| 초기화 순서 (나) 빈 DB에 앱 먼저(Flyway V1~V11 적용 후 카탈로그 없음 안내로 멈춤) → SQL → 앱 | 기동 성공(Flyway 기록과 마이그레이션 파일 일치) |
| 실행 이미지 단계 + MySQL 8.4.13 컨테이너, 메모리 512MB, Railway식 환경변수 | 기동 8초, 메모리 약 390MB, 사용자 uid 10001, `/` `/duels` `/rooms/new` `/login` `/signup` `/api/rooms/_ping` 사진·독립 게임 200 |
| 동시 참여 (API) | 서로 다른 쿠키 3개가 같은 배틀방에 입장(3명 확인), 2개가 같은 메뉴 정하기 방에 입장 |
| HTTPS 프록시 뒤 | `X-Forwarded-Proto: https`에서 쿠키 `Secure`, HSTS 헤더 확인 |
| **미검증** | Dockerfile **1단계(이미지 안 Gradle 빌드)**: 이 환경에서 Maven Central·Docker Hub가 요청 제한(429)으로 막혀 끝까지 돌리지 못했다. 같은 명령(`./gradlew :app:bootJar -x test`)은 로컬에서 성공했고, 2단계는 그 jar로 검증했다. Railway 첫 빌드 로그로 확인한다 |
| **미검증** | Railway 실제 배포, 서브도메인 이름 사용 가능 여부, 실제 기기 동시 접속 |
