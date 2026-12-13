# 오늘 뭐 빼? v1.1 공통 구현 규격

버전 1.1 · 2026-12-12 · 기준 main `3e4ffaf` · 브랜치 `feature/contract`

두 팀원이 각자 Claude Code로 병렬 개발할 때 **같은 기준으로 코드를 쓰기 위한 계약**이다.
이 문서에 있는 것은 다시 설계하지 않고 그대로 쓴다. 바꿔야 하면 PR에 "규격 변경"으로 적고 두 사람이 합의한다.

- 서비스 정책의 정본: 핸드오프 v1.1 `02_SPEC/01_SERVICE_SPEC_FINAL.md`, `02_UX_SPEC_FINAL.md`
- 데이터의 정본: `data/catalog/` (FOOD_CATALOG v0.3.1 + integration_lab v0.5 데이터, 손대지 않음)
- 추천 알고리즘의 정본: `reference/integration_lab_v0.5/` (Python 참조 구현, `approved_config(room_key)`)
- 공식 평가 기준: 교수님 배포 「기말 프로젝트 평가 기준」 (제출 기간 10/26 ~ 12/18)

## 0. 담당과 원칙

| 담당 | 영역 |
|---|---|
| **A 서비스** | 최초 메뉴 결정·계열 집계, 고정 참가자 N, 동점 방식 투표·결선·룰렛, 실패 후 재추천 투표, 추천 알고리즘 Java 이식, 결과 모델, 일반 메뉴 결정 UX, 모임·기록·캘린더, 전체 디자인, 최종 통합 |
| **B 데이터·독립** | Menu Data Builder 확장(카탈로그 DB 반영), 계열·특징·이유 데이터 연결, 기존 데이터·ID 보존, 독립 메뉴 배틀(온라인·로컬), 기존 독립 게임·평가 증빙 보존, 회원·게스트·입출력·검증·보안·CSV 점검 |

- 이미 결정된 정책과 데이터를 임의로 바꾸지 않는다. 데이터 파일은 사람이 고치지 않는다.
- 기존 테스트(108개)는 계속 통과해야 한다. 정책 변경 때문에 기대값을 바꾸는 테스트는 PR 본문에 이유를 적는다.
- main 기록을 고치거나 강제 Push하지 않는다. 머지는 사람이 한다.
- 수업 기술 범위(Spring Boot 3계층, JPA/JdbcTemplate, Thymeleaf, Spring Security, 바닐라 JS)를 유지한다. 새 프레임워크·WebSocket·외부 상태 저장소는 쓰지 않는다.
- 상대 담당 영역의 파일을 고쳐야 하면 먼저 공유하고, PR에 상대를 리뷰어로 지정한다.

## 1. 식별자

| 대상 | 식별자 | 예 | 쓰는 곳 |
|---|---|---|---|
| 음식 | **`canonical_key`** | `삼겹살`, `돼지갈비구이` | 서비스 코드, API, 집계, 기록. `menu.canonical_key` (UNIQUE) |
| 음식 (TSV 연결용) | `catalog_key` = TSV의 `menu_key` | `pork-belly-01` | TSV ↔ DB 대조, Builder. `menu.catalog_key` (UNIQUE) |
| 계열 | **`family_key`** = TSV의 `family_id` | `pork-belly` | 계열 집계, 노출. `menu_family.family_key` |
| 특징 / 이유 | `tag_id` / `reason_id` | `raw_fish` / `meat_positive` | 추천 알고리즘 |
| DB 숫자 id | `menu.id` 등 | | **같은 DB 안의 외래키에만.** 환경마다 다르므로 API·파일·테스트 기대값에 쓰지 않는다 |

서비스 코드의 음식 식별자는 `canonical_key` 하나다. TSV의 `menu_key`는 `catalog_key`로 함께 저장해서 TSV ↔ DB 대조에 쓴다. 둘 다 UNIQUE라 서로 바꿔 찾을 수 있다(`snapshot().menuByCatalogKey`).

`canonical_key` 정하는 법 (`TsvCatalogReader`가 이미 구현):
- 기존 DB 메뉴 110개는 TSV의 `existing_canonical_key`를 그대로 쓴다. 이름이 바뀐 6개(예: 화면 이름 `돼지갈비`, 키 `돼지갈비구이`)도 키는 유지해서 과거 기록이 그대로 연결된다.
- 신규 113개는 화면 이름을 `MenuKeys.normalize()`로 정규화한 값이다. 제출용 덤프(메뉴 726개, 별칭 172개)와 겹치는 키·별칭이 없는 것을 확인했다.
- `existing_db_id`는 카탈로그를 만들 때의 DB id 기록일 뿐이다(`Menu.legacyDbId`). 연결에 쓰지 않는다.

대분류: `DisplayCategory` enum 7개 (`KOREAN, CHINESE, JAPANESE, WESTERN, BUNSIK, CHICKEN_BURGER, OTHER`).
- TSV에는 한국어 라벨(`치킨·버거`)로, DB와 API에는 **enum 이름**(`CHICKEN_BURGER`)으로 쓴다. 화면 라벨은 `labelKo()/labelEn()`.
- 기존 `MenuCategory`(5분류)와 `menu.category`, `room_menu.category`는 과거 기록·CSV 호환용으로 남긴다. 카탈로그 메뉴의 5분류 값은 TSV의 `suggested_legacy_category`다.

## 2. DB 스키마 (V4)와 소유권

`app/src/main/resources/db/migration/V4__catalog_contract.sql`. 구조만 만들고 데이터는 넣지 않는다.

| 테이블 | 원본 TSV | 소유(쓰기) | 비고 |
|---|---|---|---|
| `menu_family` | menu_families.tsv | B | 135계열. `is_fixed`=매 방 고정(대분류마다 3개) |
| `menu` (컬럼 추가) | menu_catalog.tsv | B | `catalog_key`가 NULL이면 카탈로그 밖 메뉴 |
| `menu_alias.catalog_status` | menu_alias_suggestions.tsv | B | NULL이면 기존 Builder·기본 별칭 |
| `feature_tag` | feature_dictionary.tsv | B | 59개 |
| `tag_relation` | tag_relations.tsv | B | IS_A 15, RELATED 4, OPPOSITE_AXIS 2 |
| `menu_feature` | menu_features.tsv | B | 메뉴 × 특징 **전체 행렬**(223 × 59)과 근거·검토 상태 |
| `menu_feature_policy` | menu_feature_policy.tsv | B | 매운맛 운영값, 질문 후보 등 |
| `reason` | reason_dictionary.tsv | B | 49개. `recent_negative`는 tag 없음 |
| `menu_reason_option` | menu_reason_options.tsv | B | 메뉴별 질문 가능한 이유, 표시 순서, 절대 제외 조건(veto/strict), 효과 |
| `menu_independent_option` | menu_independent_options.tsv | B | 갑각류 알레르기 등. **`safety_verified=0`이면 배포 금지** (명세 §10) |
| `room_grid_item` | — | A | 방 생성 시 한 번 확정하는 노출 목록(대분류마다 최대 12, 같은 방에 같은 계열 한 번) |
| 그 밖의 방·투표·결과·모임 테이블 | — | A | 결과 모델·참가자 스냅샷 변경은 A가 새 마이그레이션으로 |
| `app_user`, `guest_identity` | — | 공통 | 바꿔야 하면 합의 |

`menu`에 추가된 컬럼: `catalog_key, family_key, display_category, active, grid_eligible, search_eligible, expand_eligible, expand_order, variant_weight, exposure_group, mapping_status, original_category, image_status, image_note, feature_status, catalog_version`.

V5(`V5__catalog_order_and_source.sql`, B)가 DB에서 TSV를 손실 없이 되살리는 데 필요한 열을 더한다. 모두 NULL 허용 또는 기본값이 있어 기존 행·코드에 영향이 없다.
- `menu.catalog_order`(TSV 행 순서, UNIQUE, **NULL이 아니면 현재 카탈로그 메뉴**), `menu.legacy_db_id`(`existing_db_id`), `menu.catalog_source_ref`(TSV `source_ref`. 기존 `source_ref`는 행의 출처라 덮어쓰지 않는다)
- `menu_family / feature_tag / tag_relation / reason`의 `display_order`, `menu_alias.catalog_order`, `menu_alias.catalog_added`(카탈로그 반영이 새로 넣은 별칭)

반영 규칙 (Builder `catalog` 명령, `data-builder/README.md`):
1. 기존 메뉴는 `canonical_key`로 찾아 **UPDATE**한다(이름 `name_ko`, 영문명, 5분류 `suggested_legacy_category`, 카탈로그 열). 신규 메뉴만 INSERT하고 `source_ref`는 `catalog:v0.3.1:<menu_key>`. 값이 같으면 쓰지 않는다.
2. 카탈로그에 없는 **데이터 메뉴**(`source_ref`가 `default:`·`mfds-nutri-std:`·`catalog:`이거나 이전 카탈로그 메뉴)는 `active=FALSE`로만 바꾼다. **지우지 않는다.** 과거 방·모임이 이 메뉴를 참조하고, 데이터 생성 프로그램의 근거이기 때문이다. 사용자가 만든 메뉴(`group:` 등)는 건드리지 않는다.
3. 다시 실행해도 결과가 같아야 한다(멱등). 한 트랜잭션. 카탈로그 키·별칭이 이미 다른 메뉴에 연결돼 있으면 전부 롤백하고 종료 코드 3.
4. 반영 결과를 리포트로 남긴다(`catalog-report.json/md`, 파일별 행 수·SHA-256, 반영 건수).
5. 반영 후 DB에서 읽은 데이터가 TSV에서 읽은 데이터와 **완전히 같아야 한다**(§3의 동등성 테스트, `JdbcCatalogQueryTest`).
6. 공공데이터 Builder(`--apply`)는 카탈로그 메뉴(`catalog_key` 있음)를 건너뛰고, 카탈로그 반영 후에는 새 행을 비활성으로 넣는다(리포트의 "음식 카탈로그 관리"). 두 명령은 어떤 순서로 다시 돌려도 서로의 결과를 바꾸지 않는다.

새 컬럼이 생겼어도 기존 JPA 엔티티는 바뀌지 않았다(ddl-auto=validate 통과). 서비스 코드는 새 컬럼을 엔티티로 읽지 말고 §3의 `CatalogQuery`로 읽는다.

## 3. 카탈로그 접근 규격 — `CatalogQuery`

패키지 `com.todaymeokkit.catalog`.

| 클래스 | 역할 |
|---|---|
| `CatalogQuery` | 서비스 코드가 카탈로그를 읽는 **유일한 통로** (인터페이스) |
| `CatalogSnapshot` | 카탈로그 전체의 불변 메모리 사본 + **DTO**(레코드). TSV 11개의 모든 열을 담고, 생성할 때 참조 무결성 검사 |
| `SnapshotCatalogQuery` | 사본 위에서 동작하는 구현. TSV 사본·DB 사본 모두 이걸로 감싼다 |
| `TsvCatalogReader` | `data/catalog/` TSV → 사본 (`fromClasspath("catalog")`, `fromDirectory(path)`) |
| `CatalogConfig` | `app.catalog.source` 값으로 구현을 고른다 (§3.4) |
| `DisplayCategory` | 7대분류 |

### 3.1 DTO (`CatalogSnapshot`의 레코드, TSV 열과 1:1)

| 레코드 | 원본 | 주요 필드 |
|---|---|---|
| `Menu` | menu_catalog | `canonicalKey, catalogKey, familyKey, nameKo, nameEn, displayCategory, legacyCategory, active, gridEligible, searchEligible, expandEligible, expandOrder, variantWeight, exposureGroup, mappingStatus, legacyDbId, sourceRef, imageStatus, imageNote, featureStatus` |
| `Family` | menu_families | `familyKey, nameKo, displayCategory, selectionType`(내부 유형), `fixed, exposureGroup, gridAvailable, expandEnabled` |
| `Alias` / `ExpandCandidate` | alias_suggestions / expand_candidates | 별칭과 상태 / 펼침 순서 |
| `FeatureTag`, `MenuFeature`, `TagRelation` | feature_dictionary, menu_features, tag_relations | 특징, 상태(`FeatureState`)·근거·검토 상태, 관계 |
| `Reason`, `ReasonOption` | reason_dictionary, menu_reason_options | 이유 사전, 메뉴별 질문·순서·절대 제외 조건·효과 |
| `IndependentOption`, `FeaturePolicy` | independent_options, feature_policy | 독립 체크, 운영 정책 |

값 종류는 enum이다: `FeatureState, Polarity, EffectDirection, EffectScope, VetoEffect, PriorityClass, TagRelationType, Opinion`.

### 3.2 조회 메서드

| 메서드 | 쓰는 곳 |
|---|---|
| `gridCandidates(category)` → `List<GridFamily(family, variants)>` | 방 생성 시 기본 그리드. **계열당 세부 메뉴 전체와 가중치를 준다.** 고정 계열 3개가 먼저 |
| `fixedFamilies`, `gridFamilies`, `gridVariants` | 위를 나눠 쓸 때 |
| `expandOptions(familyKey)` | 펼치기 (6계열, 순서 고정) |
| `search(query, limit)`, `resolve(name)` | 검색, 직접 입력 이름을 카탈로그 메뉴로 연결 |
| `menu(canonicalKey)`, `family(familyKey)`, `selectable(canonicalKey)` | 단건 조회, 과거 기록 메뉴가 지금 선택 가능한지 |
| `activeMenus()` | 추천 후보 풀 전체 |
| `snapshot()` | 특징 상태(`state`), IS_A 상위(`ancestors`), 관계(`relations`), 이유(`reasons`, `reasonOptions`), 독립 체크(`independentOptions`), 정책(`policy`) 전체 |

```java
@Service
class GridService {
    private final CatalogQuery catalog;
    GridService(CatalogQuery catalog) { this.catalog = catalog; }

    void example() {
        for (GridFamily g : catalog.gridCandidates(DisplayCategory.CHICKEN_BURGER)) {
            g.family().fixed();          // 고정 3개인가
            g.family().selectionType();  // 유형 균형 랜덤용
            g.family().exposureGroup();  // 노출 그룹 최대 2개
            g.variants();                // 후라이드·양념·간장… + variantWeight → 가중 추첨으로 대표 카드 1개
        }
        CatalogSnapshot all = catalog.snapshot();
        all.state("삼겹살", "pork"); all.ancestors("raw_fish"); all.reasonOptions("삼겹살", Polarity.POSITIVE);
    }
}
```

### 3.3 무엇을 서비스가 하고 무엇을 데이터가 하나

- **서비스(A)**: 고정 3 + 유형 균형 랜덤 9, 노출 그룹 최대 2, 계열 안 세부 메뉴 가중 추첨, 방 단위 해시 시드, `room_grid_item` 저장(명세 §6.4). 추천의 `present/absent` 판정(`spicy`는 `FeaturePolicy.spicyOperational`), 점수·그룹 선택은 `reference/integration_lab_v0.5/recommend.py`를 그대로 옮긴다.
- **데이터(B)**: 위 메서드가 정본과 같은 값을 돌려주게 하는 것. 값을 미리 줄이거나 고르지 않는다.
- 반환 객체는 불변이고, 같은 입력이면 같은 순서다.

### 3.4 가짜 구현(TSV)과 실제 구현(DB)

| `app.catalog.source` | 등록되는 구현 | 용도 |
|---|---|---|
| `none` (과도기 호환용) | 없음. `MenuCatalog`(서비스)가 `menu` 표의 **활성·검색 허용 행**으로 대체 검색·연결 | 카탈로그를 아직 반영하지 않은 기존 DB 호환용. 그리드·추천 등 카탈로그가 필요한 새 기능은 동작을 보장하지 않는다. 기본값을 `db`로 바꿀 때 대체 경로(`MenuRepository.searchActive/findActiveByKey`)와 함께 없앤다 |
| `tsv` | `SnapshotCatalogQuery(TsvCatalogReader)` | **개발·테스트 전용.** 켜면 시작할 때 경고 로그. `MySqlIntegrationTest`는 이 값으로 돈다. 로컬 개발: `APP_CATALOG_SOURCE=tsv` |
| `db` (**현재 기본값**) | `SnapshotCatalogQuery(JdbcCatalogReader)` | 운영·**최종 제출·시연**. Builder `catalog --apply`가 반영한 DB를 **시작할 때 한 번** 읽는다(다시 반영하면 재시작). 카탈로그가 비어 있으면 안내 메시지와 함께 시작하지 않는다 |

- 기본값 `db` 전환 순서: 검색 전환(#11) 병합 → Builder·DB 구현(#10) 병합 → 격리 DB 검증 → 시연 DB 반영 → 카탈로그가 들어간 제출용 덤프 갱신과 함께 전환. 반영하면 카탈로그 밖 공공데이터 메뉴 616개가 비활성이 되므로 검색이 `menu` 표를 직접 읽는 코드가 남아 있으면 반영하지 않는다(§3.5).
- 반영 운영 절차(백업 → V5 → `catalog --apply` → 앱 재시작)는 `data-builder/README.md`의 "운영 DB 반영 절차"를 따른다.
- 진행: #11 → #10 병합 후 격리 DB 검증, 카탈로그가 들어간 제출용 덤프 갱신(`db/rebuild-dump.sh`)과 함께 기본값을 `db`로 바꿨다(데이터 마무리 PR). 남은 일: `none` 대체 경로 삭제(A, `MenuCatalog`), 마이그레이션이 추가될 때마다 덤프 재생성.
- 사용자 추가 메뉴: 기존 `group:` 메뉴와 기록은 보존한다(반영이 비활성·삭제하지 않음). **앞으로는 사용자 추가 메뉴를 공용 `menu`에 새로 등록하지 않는다**(모임 교체 추천의 `Menu.userAdded`는 A의 모임 모델 개편에서 없앤다).

- 두 구현은 **같은 인터페이스와 같은 DTO**(`CatalogSnapshot` 레코드)를 쓴다. DB 구현은 DB에서 `CatalogSnapshot.Rows`를 만들어 `SnapshotCatalogQuery`로 감싸는 것을 권장한다.
- **공통 계약 테스트** `CatalogQueryContract`(test 소스, 추상 클래스): TSV 구현은 `TsvCatalogQueryTest`로 통과한다. DB 구현은 Builder로 반영한 테스트 DB를 읽는 하위 클래스를 만들어 통과해야 한다. 첫 검사가 "DB에서 읽은 행 == 정본 TSV 행"이라서, 통과하면 손실 없이 반영했다는 증거가 된다.
- 테스트 DB에 카탈로그를 넣을 때는 운영과 같은 Builder를 쓴다: `MySqlIntegrationTest.applyCatalog()` (app 테스트가 `:data-builder`에 test 의존).

### 3.5 카탈로그 밖 메뉴와 과거 기록의 경계

| 경우 | 처리 |
|---|---|
| 방 한정 직접 추가·CSV 메뉴 (명세 §7, §7.1) | 기존 `room_menu`(`origin` = `CUSTOM`/`CSV`, `catalog_menu_id` NULL)에만 둔다. **공용 `menu`에 자동 등록하지 않는다.** 먼저 `resolve(name)`으로 카탈로그 메뉴와 정확히 같은지 확인하고, 같으면 그 카탈로그 메뉴로 연결한다 |
| 그 메뉴의 계열 | 단독 계열: `CatalogQuery.CUSTOM_FAMILY_PREFIX + room_menu.name_key` (명세 §9.2 "미매핑 직접 추가는 단독 계열"). 이름이 비슷해도 합치지 않는다 |
| 그 메뉴의 이유 질문·추천 | 특징·이유 데이터가 없으므로 이유 질문을 만들지 않는다(명세 §10.2). 제안된 원래 메뉴로는 집계에 들어가지만 추천 후보 풀(`activeMenus()`)에는 없다 |
| 비활성 메뉴 (`active=FALSE`, 카탈로그 밖 기존 메뉴 포함) | 지우지 않는다. 과거 방·모임 기록은 `room_menu`의 이름·분류 스냅샷으로 그대로 보여 준다. 새 방의 그리드·검색·추천에는 나오지 않는다 |
| 모임 "지난번 선택했던 메뉴" (명세 §8) | 기록된 세부 메뉴명·사진 그대로. 지금 고를 수 있는지는 `selectable(canonicalKey)`로 구분해서 표시한다 |
| 기존 화면의 메뉴 검색 (`menu` 테이블 직접 조회) | V4 직후에는 그대로 동작한다. B가 카탈로그를 반영해 비활성 메뉴가 생기기 전에, A가 해당 검색을 `CatalogQuery.search`로 바꾼다. 순서: A의 검색 전환 PR → B의 반영 실행 |

## 4. 데이터 파일

| 위치 | 내용 | 규칙 |
|---|---|---|
| `data/catalog/*.tsv` (11개) | 카탈로그 v0.3.1 4개 + lab v0.5 데이터 7개 | 정본. 사람이 고치지 않는다. Gradle이 앱 classpath `catalog/`로 복사한다 |
| `data/catalog/README.md` | 출처, 파일별 역할, SHA-256 | |
| `reference/integration_lab_v0.5/` | Python 참조 구현, 테스트, 시나리오 입력 53개 | Java 이식의 기준. `python -m unittest test_decision test_flow test_approved_policy`(38개 통과), `python run_integration.py`(summary.tsv 동일 재현) |

## 5. 인증·게스트

- 일반 방·모임·기록: 기존 방식을 그대로 쓴다 — `ActorResolver`, 게스트 쿠키 `TMK_GUEST`(`guest_identity` 테이블), Spring Security 세션 로그인, 쿠키 CSRF(`X-XSRF-TOKEN`).
- 메뉴 배틀: §9 참고 (DB를 쓰지 않는 방식).
- 보안 설정(`SecurityConfig`)과 공통 예외 형식(`ApiException` → `{code, message}`)은 공통 파일이다. 바꾸기 전에 공유한다.

## 6. API·화면 경로 경계

| 경로 | 소유 |
|---|---|
| `/api/rooms/**`, `/rooms/**`, `/join/**` | A |
| `/api/groups/**`, `/groups/**`, `/api/me/**`, `/me/**` | A |
| `/api/catalog/**` (필요할 때 추가) | A가 응답 형식을 정하고, B가 데이터 정확성을 검증 |
| `/api/duels/**`, `/duels/**` | B (온라인 배틀) |
| `/games/**` (정적, 서버 호출 없음) | B (로컬 배틀, 기존 독립 게임) |
| `/login`, `/signup`, `/logout`, CSV 업로드·다운로드 | 공통 (B가 점검, 수정 전 공유) |

- REST 원칙(자원 중심 URI, GET/POST/PUT/DELETE, 201/204/400/404/409)은 기존 API와 같게 한다.
- 실시간 갱신은 기존 방식(폴링 + `stateVersion`)을 쓴다.

## 7. 마이그레이션 규칙

- V4는 이 PR에서 만든다. **이후 번호는 main에 머지하는 순간 정한다.** 머지 전에 main을 rebase하고 다음 빈 번호로 파일 이름을 바꾼다.
- main에 들어간 마이그레이션 파일은 절대 고치지 않는다. 고칠 게 있으면 새 파일.
- 카탈로그 **데이터**는 마이그레이션으로 넣지 않는다. Builder가 넣는다(데이터 생성 프로그램의 근거).
- 확인 두 가지: (1) 빈 DB에서 V1부터 끝까지, (2) 제출용 덤프 `db/menu_battle.sql`(V2 상태)에서 올리기. 이 PR에서 둘 다 확인했다.
- 로컬 개발 DB가 꼬이면 새 DB를 만들고 덤프를 다시 넣는다. `flyway clean`이나 `repair`는 쓰지 않는다.

## 8. Git

- 브랜치: `feature/contract` → 머지 후 A는 `feature/svc-*`, B는 `feature/data-*`, `feature/duel-*`, `feature/qa-*`.
- PR은 한 주제씩 작게. 머지 전 조건: main rebase, `./gradlew clean test`(MySQL 포함) 통과, 변경 파일·DB 변경·테스트 결과를 PR 본문에.
- 공통 파일(`build.gradle`, `settings.gradle`, `SecurityConfig`, `application.yml`, `messages*.properties`, 공통 CSS, `MySqlIntegrationTest`)은 수정 전에 공유한다.
- 커밋에 DB 비밀번호, API 키, `.env`를 넣지 않는다.

## 9. 메뉴 배틀 구조 (B)

### 9.1 결론: DB 테이블을 만들지 않고 서버 메모리로 관리한다

| 비교 | MySQL 테이블 | 서버 메모리 (채택) |
|---|---|---|
| DB 의존성 | 있음 | **없음** |
| 서버 재시작 후 | 복구 가능 | 사라짐 → "방이 만료됐어요" 안내 |
| 장기 기록 | 가능 | 필요 없음 (명세 §12: 내 기록에 남기지 않음) |
| 일반 서비스와 분리 | 테이블 접두어로 | **코드·저장소 모두 분리** |
| 마이그레이션 | 필요 | 필요 없음 |
| 평가 기준 "DB와 관련 없는 추가 프로그램" | 설명 필요 | **명확** |

필요한 것:
- `DuelStore`: `ConcurrentHashMap<code, DuelRoom>`. 방 단위로 `synchronized`(또는 `ReentrantLock`)해서 동시 응원·제출·조기 마감을 직렬화한다.
- 방 코드: 기존 `RoomCode` 생성기를 재사용하고, 메모리 안에서 중복을 확인한다.
- 만료·정리: 마지막 활동 후 일정 시간(예: 2시간) 지나면 삭제. 기존 스케줄러처럼 `@Scheduled`로 1분마다 정리하고, `app.scheduler.enabled=false`면 끈다(테스트용). 방 개수 상한(예: 200)을 두고 넘으면 생성 거절(503 또는 429).
- 동기화: 방마다 `stateVersion`을 두고 클라이언트는 기존처럼 폴링한다.
- 게임 입력(후보는 자유 입력)과 판정은 음식 DB에 의존하지 않는다. 일반 메뉴 결정·모임·개인 기록과 연결하지 않고 저장하지 않는다.
- 회원은 기존 로그인 세션(회원 인증은 기존 DB 사용)을 그대로 쓸 수 있다. 게임 상태는 메모리에만 둔다.
- 참가자 식별: 게스트는 `guest_identity`(DB)를 새로 만들지 않는다. 입장할 때 서버가 방별 무작위 참가 토큰을 발급하고(HttpOnly 쿠키, Path=`/api/duels/{code}`), 메모리에서 대조한다. 로그인한 사용자는 Spring Security 세션의 이름을 기본 닉네임으로만 쓴다(DB 조회 없음).
- 보안: 입력 길이·개수 검증, 후보 이름 HTML 이스케이프, 기존 `RateLimitFilter`에 배틀 생성·입장 경로 추가, CSRF 그대로.
- 전제: 서버 한 대. 학교 프로젝트 배포 조건에서 충분하다.

### 9.2 온라인·로컬 두 모드, 판정 로직 하나

```
duel-core.js   (판정 순수 함수: 종목별 측정, 오차 계산, 승자·동점 판정)
   ├─ 온라인 모드  /duels/{code}  각자 기기에서 참가. 서버(메모리)는 방·응원·마감·제출 기록만 관리
   └─ 로컬 모드   /games/...      서버·DB·로그인 없이 기기 하나로 차례대로 대결
```
- 기존 `standalone.js`의 5초 맞추기를 `duel-core.js`로 옮겨 첫 실력 종목으로 쓴다.
- 온라인 모드의 승자는 서버가 같은 규칙(Java)으로 다시 계산한다. 클라이언트 값을 그대로 믿지 않는다. JS와 Java가 **같은 테스트 케이스(입력→승자)** 를 공유한다.
- `game-core.js`(룰렛·핀볼·사다리)는 일반 방의 동점 룰렛이 쓰므로 지우지 않는다. 사용자 게임 탭은 v1.1 명세대로 메뉴 배틀 중심으로 구성하고, 기존 독립 게임 페이지는 소스와 평가 증빙을 보존한다(메뉴 노출 여부는 마지막에 결정).
- 화면 문구와 샘플은 음식 결정으로 유지한다. 공식 기준의 "웹사이트와 전혀 관련 없는 프로그램은 평가하지 않음" 조건 때문이다.

### 9.3 평가 기준 원문과 대조

추가 점수 2) "DB의 데이터와 관련된 것이 아닌 추가 프로그램 (20점)":
- 예시 "브라우저에서 실행되는 게임" → 해당.
- "웹 사이트 구축에 들어가는 기본적인 로직은 평가 대상이 아님" → 일반 방 기능과 코드·저장소를 분리하고, 서버 없이 도는 로컬 모드를 둬서 별도 프로그램임을 보여준다.
- "본인이 개발하는 웹 사이트와 전혀 관련 없는 부가점수용 프로그램은 평가하지 않음" → 음식 결정이라는 서비스 목적을 유지한다.
- 서버 없이 실행되는 것 자체는 원문의 필수 조건이 아니다. 원문에 "최종본이 아님"이라고 되어 있으므로, 확정이 필요하면 교수님께 확인한다.

## 10. 디자인

- 공통 CSS 변수와 컴포넌트(버튼, 카드, 탭, 칩, 하단 고정 바, 타이머, 오류 표시)는 A가 소유한다.
- 배틀 화면도 같은 파일을 가져다 쓴다. 필요한 컴포넌트는 A에게 요청하거나, 배틀 전용 파일에 만들고 통합 때 합친다.
- 한국어·영어(`messages*.properties`, `i18n/server-en.tsv`)를 같이 갱신한다.

## 11. 테스트

- V4 적용 직후 기존 기능: 기존 108개 테스트가 V4 스키마 위에서 그대로 통과한다. 제출용 덤프에서 올린 DB로 앱이 기동한다.

```bash
TEST_DB_URL='jdbc:mysql://localhost:3306/<테스트 DB>' TEST_DB_USERNAME=menu_app TEST_DB_PASSWORD='<비밀번호>' ./gradlew clean test --rerun
```
- MySQL 통합 테스트는 `MySqlIntegrationTest`를 상속한다. 매 테스트 전에 방 데이터와 V4 카탈로그 테이블을 비운다(`cleanCatalogTables()`).
- DB에 카탈로그가 필요한 테스트는 `applyCatalog()`를 부르고, 끝나면 `cleanCatalogTables()`로 되돌린다(추가 행 삭제, 대표 메뉴 이름·활성 복원).
- 이 PR 기준: 전체 120개 통과(기존 108 + 공통 계약·TSV 10 + V4 스키마 2).
- `feature/data-catalog` 기준: 전체 135개 통과(+ DB 계약 6, 반영 멱등·비활성·충돌 롤백·빈 카탈로그 4, Builder 입력 검사 4, 반영 후 공공데이터 재실행 1).
- 추천 이식(A)은 `reference/integration_lab_v0.5/results/*_input.json` 시나리오를 Java 테스트로 옮겨 Python과 같은 결과인지 비교한다.

## 12. 아직 정하지 않은 것

- 기존 독립 게임 페이지를 사용자 메뉴에서 뺄지 (소스는 보존)
- 메뉴 배틀 종목 수, 기록 없음 처리, 측정 정밀도 (명세 §12 미결)
- 메뉴 사진 공급자 (적법성·요금·장애 대응 검증 후, 핵심 로직과 분리)
- 실제 LMS 마감일·발표 일정
