# Menu Data Builder

공공데이터포털의 **식품의약품안전처 통합식품영양성분정보**(「전국통합식품영양성분정보표준데이터」)를 읽어
'오늘 뭐 빼?' 서비스에 맞는 **식사 메뉴 카탈로그**로 정제하고 MySQL에 저장하는 **독립 Java 프로그램**이다(명세 §10, FR-08).
웹 앱의 CSV 업로드(방장이 특정 방에 후보를 추가하는 기능)와는 별개다.

- 데이터 출처·이용조건·매핑·실측 결과: [`../data/sources.md`](../data/sources.md)
- 실제 실행 결과: [`../data/output/report.md`](../data/output/report.md)

## 무엇을 하나

```
원본 CSV 354,831행 ──adapt──▶ 음식 19,669행 ──정제──▶ 메뉴 723개 ──--apply──▶ MySQL menu / menu_alias
 (가공식품 335,162 제외)          (제외 10,960 · 병합 7,929 · 보류 57)        (신규 706 + 대표 메뉴 일치 17)
```

1. 원본 읽기(UTF-8 BOM·EUC-KR·gzip 자동 처리), 필수 열 확인
2. 필요한 필드만 추출: 식품코드·식품명·데이터구분명
3. 식사 메뉴가 아닌 것 제외: 가공식품, 음료, 디저트·제과, 반찬, 양념, 단일 식재료
4. 음식명 정규화: 제공기관의 `대표명_세부명`에서 대표명, NFKC·공백 정리
5. 확실한 중복만 통합: 같은 대표명, 공백만 다른 표기, 명시한 별칭. 비슷한 이름은 합치지 않고 검수 참고
6. 한식·중식·일식·양식·기타로 분류 (규칙 충돌·미해당은 임의로 정하지 않고 보류)
7. 검증: 빈 값·길이·분류값·키 중복, 행 수 검산
8. MySQL 저장: 단일 트랜잭션 upsert, 재실행해도 중복 없음, 아무것도 지우지 않음
9. 리포트: `report.json`, `report.md`(변환 전후 예시), `review.csv`, `excluded.csv`

원본에 없는 음식명·분류·영양정보를 만들지 않는다. 영어명(`name_en`)은 비워 두고, 알레르기 정보는 `UNKNOWN`이다.

## 준비

- Java 17 이상
- (DB 저장 시) 앱이 한 번 실행되어 Flyway 마이그레이션이 끝난 MySQL 8 (`menu`, `menu_alias` 테이블)

## 실행 (처음부터 재현)

저장소 루트에서 실행한다. Windows는 `gradlew.bat`, `data-builder.bat`을 쓴다.

```bash
./gradlew :data-builder:installDist
```

### 1) 원본 준비 — 둘 중 하나

저장소에 원본 보관본(`data/source/mfds-nutri-std.csv.gz`)이 들어 있어 바로 2)로 가도 된다. 새로 받으려면:

```bash
./data-builder/build/install/data-builder/bin/data-builder fetch --out data/source/mfds-nutri-std.csv
```

또는 브라우저로 https://www.data.go.kr/data/15100064/standard.do → 아래 '데이터 목록'의
**식품의약품안전처_통합식품영양성분정보** → 팝업의 CSV 다운로드. (페이지 위쪽 'CSV 다운로드' 버튼은 50,000행에서 잘린다.)

### 2) 원천 → 중간 CSV

```bash
./data-builder/build/install/data-builder/bin/data-builder adapt \
  --format mfds-nutri-std --input data/source/mfds-nutri-std.csv.gz --output data/raw.csv
```

`data/raw.csv`(source_id,raw_name,category_hint)와 `data/raw.csv.meta.json`(원본 행 수·SHA-256)이 생긴다.

### 3) 정제 (파일만)

```bash
./data-builder/build/install/data-builder/bin/data-builder \
  --input data/raw.csv --rules data/rules --output-dir build/menu-builder
```

### 4) 정제 + MySQL 저장

```bash
export DB_URL='jdbc:mysql://localhost:3306/menu_battle'
export DB_USERNAME='menu_app'
export DB_PASSWORD='비밀번호'
./data-builder/build/install/data-builder/bin/data-builder \
  --input data/raw.csv --rules data/rules --output-dir build/menu-builder --apply
```

같은 명령을 한 번 더 실행하면 `inserted=0 updated=0`이 나와야 한다.

이클립스에서는 `data-builder` 프로젝트의 `MenuDataBuilder.java` → Run As → Java Application,
Run Configurations의 Arguments에 위 인자, Environment에 `DB_*` 세 값을 넣는다(작업 폴더는 저장소 루트).

## 출력

| 파일 | 내용 |
|---|---|
| `normalized.csv` | `canonical_key,name,category,allergen_status,allergen_tags,source_ref` (키 정렬) |
| `review.csv` | `source_id,raw_name,canonical_key,reason` — 보류(저장 안 함)와 `SIMILAR_NAME` 참고 |
| `excluded.csv` | 제외된 행과 근거 규칙 |
| `report.json` | 입력 SHA-256, 규칙 버전, 원천 메타, 건수, 사유별·규칙별 건수, 정식 키→원본 ID, DB 반영 결과 |
| `report.md` | 사람이 읽는 요약과 변환 전후 예시 |

검산: `입력 행 = 제외 + 보류 + 최종 메뉴 + 병합된 추가 행` (맞지 않으면 실패).

종료 코드: `0` 성공(보류 행이 있어도 정상), `2` 입력·규칙 오류, `3` DB 적용 실패(롤백, 정제 파일과 실패 상태는 남김).

## DB 반영 규칙

- `canonical_key`(소문자·공백 제거) 기준 upsert, **단일 트랜잭션**
- 대표 메뉴 20개(`default_position` 있음)와 키가 같으면 기존 행을 그대로 두고 매칭 건수만 센다
- Builder가 넣은 행(`source_ref`가 `mfds-nutri-std:`로 시작)만 이름·분류·출처를 갱신. 사람이 입력한 알레르기 값은 유지
- 다른 출처(직접 추가·다른 데이터셋)의 행과 키가 겹치면 **적용 중단·롤백**(종료 코드 3)
- 아무것도 지우지 않는다. 이번 입력에 없는 이전 Builder 행은 건수만 보고
- `menu_alias`: 원본의 띄어쓰기 표기(예: `김치 볶음밥`)와 승인 별칭(예: `닭튀김`→치킨)을 추가, 기존 별칭은 바꾸지 않음
- 스키마 변경 없음(기존 `menu`, `menu_alias` 사용). 확장 메뉴는 `default_position`이 비어 있어 대표 20개와 구분된다
- 음식 카탈로그가 관리하는 메뉴(`catalog_key` 있음)는 건드리지 않고 건수만 센다(리포트 "음식 카탈로그 관리")
- 카탈로그가 이미 반영된 DB에서는 새로 넣는 행을 `active=FALSE`로 넣는다(카탈로그 밖 메뉴는 비활성이라는 규칙 유지, 리포트 "추가 중 비활성")

앱에서는: 새 메뉴 목록·새 방은 계속 **대표 20개**로 시작하고, 목록 편집 검색(`/api/menus`)과
방 1차의 '다른 메뉴 추가' 검색에서 확장 메뉴를 찾아 쓸 수 있다.

## 음식 카탈로그 반영 (`catalog`)

`data/catalog`의 음식 카탈로그 v0.3.1과 특징·이유 TSV 11개를 V4·V5 테이블에 반영한다 (`docs/CONTRACT.md` §2).

```bash
./gradlew :data-builder:run --args="catalog --catalog ../data/catalog --output-dir ../build/catalog"
```

```bash
DB_URL='jdbc:mysql://localhost:3306/menu_battle' DB_USERNAME=menu_app DB_PASSWORD='<비밀번호>' ./gradlew :data-builder:run --args="catalog --catalog ../data/catalog --output-dir ../build/catalog --apply"
```

- `--apply` 없이: 형식·참조 무결성(계열·특징·이유·별칭·펼침 후보·메뉴×특징 행렬 등)을 검사하고 리포트만 쓴다. 문제는 모두 모아 한 번에 보여 준다(종료 코드 2)
- `--apply`: 단일 트랜잭션. 기존 메뉴는 `canonical_key`로 UPDATE, 신규만 INSERT(`source_ref` `catalog:v0.3.1:<menu_key>`)
- 카탈로그 밖 데이터 메뉴(`default:`·`mfds-nutri-std:`·이전 카탈로그)는 `active=FALSE`로만 바꾸고 **지우지 않는다**. 사용자가 만든 메뉴는 그대로
- 별칭: 없으면 추가(`catalog_added`), 같은 메뉴를 가리키면 카탈로그 상태만 기록, 다른 메뉴의 별칭이면 전부 롤백(종료 코드 3)
- 특징·이유·관계·정책 표는 내용이 다를 때만 다시 쓴다. 같은 입력으로 다시 실행하면 변경 0
- 출력: `catalog-report.json`, `catalog-report.md` (파일별 행 수·SHA-256, 반영 건수, 실패 사유)
- 반영 후 앱을 `APP_CATALOG_SOURCE=db`로 켜면 DB에서 카탈로그를 읽는다. 실제 운영 DB 반영은 서비스 검색이 카탈로그로 바뀐 뒤에 한다(공공데이터 메뉴가 비활성이 되므로)

### 운영 DB 반영 절차

실제 반영은 승인된 대상 DB에서만 한다. 먼저 같은 덤프로 만든 격리 DB에서 1~5를 그대로 해 본다.

1. **백업**: 앱을 멈추고 `mysqldump --single-transaction --routines menu_battle > backup-YYYYMMDD.sql`
2. **V5 마이그레이션**: 새 버전 앱을 기본 설정(`none`)으로 한 번 기동하면 Flyway가 V5까지 올린다. 기동·홈 화면을 확인하고 멈춘다
3. **검사만**: `catalog --catalog data/catalog --output-dir build/catalog` → 종료 코드 0, `catalog-report.md`의 SHA-256이 `data/catalog/README.md`와 같은지 확인
4. **반영**: 같은 명령에 `--apply`. 첫 반영 기준(제출용 덤프): 신규 113 · 갱신 110 · 비활성 616 · 계열 135 · 별칭 추가 23/기존 8. 종료 코드 3이면 롤백된 것이므로 리포트의 충돌 목록을 보고 고친 뒤 다시 실행
5. **재실행 확인**: 한 번 더 `--apply` → 모든 항목 unchanged, derived unchanged
6. **앱 재시작**: `APP_CATALOG_SOURCE=db`로 기동 → 로그 "DB에서 메뉴 223개", 검색·방 만들기·모임 목록 확인
7. 리포트(`catalog-report.json/md`)를 증빙으로 보관한다. 되돌릴 때는 1의 백업을 복원한다

카탈로그 TSV를 바꿔 다시 반영했을 때도 4~6을 반복한다(`db` 구현은 시작할 때만 읽으므로 재시작 필요).

**제출용 덤프 다시 만들기**: `db/rebuild-dump.sh`가 격리 DB(`WORK_DB`, 기본 `menu_battle_rebuild`)에서
기존 덤프 복원 → 앱 기동(Flyway, 스케줄러 끔) → `catalog --apply` 2회(두 번째 변경 0 확인) → `mysqldump`를 한 번에 한다.
마이그레이션이 추가되면(제출 직전 포함) 다시 돌리고 복원·기동을 확인한다.

```bash
DB_USERNAME=menu_app DB_PASSWORD='<비밀번호>' ADMIN_USER=root ADMIN_PASSWORD='<관리자 비밀번호>' db/rebuild-dump.sh
```

## 규칙 바꾸기 (`data/rules`)

| 파일 | 형식 | 용도 |
|---|---|---|
| `aliases.csv` | `alias,canonical` | 명시한 표기만 합침 (한 단계, 연쇄·순환·중복 금지) |
| `exclude_rules.csv` | `match,pattern,reason` | 제외. reason: BEVERAGE, DESSERT_BAKERY, SIDE_DISH, CONDIMENT, SINGLE_INGREDIENT |
| `category_rules.csv` | `priority,match,pattern,category` | 분류. 같은 priority에서 둘 이상 나오면 보류 |
| `category_overrides.csv` | `canonical_key,category` | 검토로 정한 분류 (가장 우선) |

`match`: `exact`, `prefix`, `suffix`, `contains`. 패턴은 공백을 뺀 키와 비교한다. `#`로 시작하는 줄은 주석.
잘못된 규칙 파일이면 실행 전에 거부한다(종료 코드 2). 규칙 버전(내용 해시)은 리포트에 남는다.

## 테스트

```bash
./gradlew :data-builder:test
```

정제 규칙·규칙 검증·어댑터(UTF-8/EUC-KR/gzip)·종료 코드는 합성 테스트 데이터로 확인한다(실제 공개 데이터가 아님).
MySQL 적용 테스트(재실행 변경 0, 대표 메뉴 보존, 충돌 시 롤백, 알레르기 값 유지)는
`TEST_DB_URL`·`TEST_DB_USERNAME`·`TEST_DB_PASSWORD`가 있을 때 실행된다(앱 README의 테스트 DB와 같음).
