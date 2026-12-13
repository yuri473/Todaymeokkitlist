# 음식 카탈로그 데이터 (정본)

v1.1 서비스가 쓰는 음식·계열·특징·이유 데이터. **사람이 고치지 않는다.** 규격은 [`../../docs/CONTRACT.md`](../../docs/CONTRACT.md).

- 출처: 팀이 만든 `CLAUDE_HANDOFF_v1.1_TEAM` 패키지
  - `03_DATA/FOOD_CATALOG_v0.3.1/` → 앞 4개 파일
  - `03_DATA/integration_lab_v0.5/data/` → 뒤 7개 파일 (`menu_catalog_source.tsv`는 `menu_catalog.tsv`와 같은 파일이라 넣지 않음)
- 앱은 Gradle `processResources`로 classpath `catalog/`에 복사해서 읽는다 (`TsvCatalogReader.fromClasspath("catalog")`).
- Menu Data Builder의 `catalog` 명령이 이 폴더를 검사하고 DB에 반영한다 (`data-builder/README.md`). 앱의 `TsvCatalogReader`와 같은 규칙이며, DB에서 읽은 결과가 이 TSV와 같은지는 `JdbcCatalogQueryTest`가 확인한다.

| 파일 | 행 | 내용 |
|---|---|---|
| `menu_catalog.tsv` | 223 | 세부 메뉴: 계열, 7대분류, 노출·검색·펼침 여부, 가중치, 기존 DB 매핑 |
| `menu_families.tsv` | 135 | 계열: 고정 여부(대분류마다 3개), 내부 유형, 노출 그룹 |
| `expand_candidates.tsv` | 17 | 펼치기 6계열의 세부 메뉴 순서 |
| `menu_alias_suggestions.tsv` | 31 | 검색 별칭 |
| `feature_dictionary.tsv` | 59 | 특징 태그 |
| `menu_features.tsv` | 13,157 | 메뉴 × 특징 상태(있음·파생·없음·미확인)와 근거 |
| `tag_relations.tsv` | 21 | 특징 관계(IS_A·RELATED·OPPOSITE_AXIS) |
| `reason_dictionary.tsv` | 49 | 이유 사전 |
| `menu_reason_options.tsv` | 851 | 메뉴별 질문 가능한 이유·순서·조건·효과 |
| `menu_feature_policy.tsv` | 223 | 메뉴별 운영 정책 |
| `menu_independent_options.tsv` | 9 | 독립 체크(갑각류 알레르기). 안전 검증 전 배포 금지 |

SHA-256 (핸드오프 `MANIFEST.sha256`과 같음):

```
beb3b34e499314bfaeb924407ca5ad4e071140a0ae8936ba27d39bb94b504f3a  expand_candidates.tsv
e0e28fee8310007d941e44e58ddfb0697a91faf228c26789b33c1fc7eaa81196  feature_dictionary.tsv
80fa60df8ecf148b4949418002905d5fa6d94173c66a3f37e26c861629dd9534  menu_alias_suggestions.tsv
08059f2e5d91979d0c27a318e45a03970786b4598ba17bab068872888675cf9d  menu_catalog.tsv
dbf10186d69a8c34977a5c4efe2c6c79a96a3e8fe636680c84e0a5e16643c838  menu_families.tsv
ec88cb8a06977b31bc31bf35c2f45af5b7694bb7d891585d13e33a5c24b61936  menu_feature_policy.tsv
92d1ac966537b3da58976009896260e9ef11b0b26472a55f8151eca212e7039b  menu_features.tsv
94b7638f3e7f37c0ba25fb00c22746934fbdfc80d566f860ad3c22e3708e8558  menu_independent_options.tsv
1515bd4d0673569756b6a38eb88298741641adf937274964711a2732ce5e8064  menu_reason_options.tsv
37a4d14e77b39b7fcf6a7f6e8c8524faf3a5edbdeacd51d6f7770e0381a762af  reason_dictionary.tsv
c1daea15d9f0821e3d35aca4f69f9aa57ea1d45f535ee99d71e6b9302df2fd4b  tag_relations.tsv
```
