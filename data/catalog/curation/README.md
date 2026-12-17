# 음식 카탈로그 v0.3.1 큐레이션 자료 (평가 증빙)

`data/catalog/`의 TSV(정본)가 **어떻게 만들어졌고 무엇이 자동이고 무엇이 사람의 결정인지**를 남긴다.
이 폴더의 파일은 팀 핸드오프 패키지 `CLAUDE_HANDOFF_v1.1_TEAM/03_DATA/FOOD_CATALOG_v0.3.1/`에서 그대로 복사했다(내용 수정 없음).
핸드오프의 `README.md`는 이름이 겹쳐 `HANDOFF_README.md`로 바꿔 두었다.

## 1. 데이터가 만들어진 단계

| 단계 | 누가·무엇으로 | 결과 | 근거 파일 |
|---|---|---|---|
| ① 공공데이터 정제 | **프로그램(자동, 규칙 기반)**: Menu Data Builder `run` — 식약처 통합식품영양성분정보 354,831행 → 제외·통합·분류 규칙 | 기존 DB 메뉴 726개(대표 20 + 공공데이터 706) | `data/sources.md`, `data/rules/`, `data/output/report.md` |
| ② 기존 메뉴 감사 | **사람(수동 검토)**: 726개를 하나씩 카탈로그에 남길지(`KEEP_MAP`) 기록만 보존할지(`INACTIVE_REVIEW_PRESERVE_HISTORY`) 결정 | KEEP_MAP 110 / INACTIVE 616 | `existing_menu_audit.tsv` |
| ③ 계열·노출 설계 | **사람(수동 큐레이션)**: 135계열, 대분류마다 고정 3계열, 기본 노출 160 / 검색 전용 63, 펼치기 6계열 17개, 가중치·노출 그룹, 별칭 31개 | `menu_catalog.tsv`, `menu_families.tsv`, `expand_candidates.tsv`, `menu_alias_suggestions.tsv` | `CATALOG_REVIEW.md`(전수 검수표), `family_review.tsv`, `prior_v02/v03_change_audit.tsv` |
| ④ v0.3 → v0.3.1 수정 | **스크립트(반자동)**: 사용자가 정한 변경(샌드위치 기본 노출은 서브웨이만, 비빔밥은 육회비빔밥만, 서브웨이 신규)을 `build_catalog_v031.py`가 적용하고 불변식을 `assert`로 검사 | 223개 / 135계열 | `build_catalog_v031.py`, `change_audit.tsv`, `validation.txt`, `NEXT_POLICY.md` |
| ⑤ 특징·이유 | 통합 검증 v0.5 자료(사람이 승인한 정책 + 검증 스크립트) | 특징 13,157행, 이유 851행 등 7개 파일 | `reference/integration_lab_v0.5/REPORT.md`, 같은 폴더의 `test_*.py` |
| ⑥ DB 반영 | **프로그램(자동)**: Menu Data Builder `catalog --apply` — 11개 TSV 검사 후 한 트랜잭션으로 반영, 재실행 시 변경 0 | 신규 113 · 갱신 110 · 비활성 616 · 계열 135 · 별칭 23+8 | `evidence/builder/catalog/catalog-report-*.md` |

②와 ⑥이 서로 맞는지 확인했다: 감사표의 `KEEP_MAP` 110 = 반영의 **갱신 110**, `INACTIVE` 616 = **비활성 616**,
`menu_catalog.tsv`에서 기존 DB id가 없는 113행 = **신규 113**. 비활성은 삭제가 아니어서 과거 방 기록은 그대로 보인다.

## 2. 재현 조건

- **정본 TSV ↔ 핸드오프**: `data/catalog/*.tsv` 4개(카탈로그·계열·펼치기·별칭)는 핸드오프 v0.3.1 파일과 바이트 단위로 같다. 11개 파일의 SHA-256은 `data/catalog/README.md`, 반영 리포트에 있다.
- **`build_catalog_v031.py`**: 입력으로 원본 `FOOD_CATALOG_v0.3.zip`을 받는다(`python3 build_catalog_v031.py <v0.3.zip>`).
  이 원본 ZIP은 이번 핸드오프에 들어 있지 않아 **이 저장소에서 스크립트를 다시 실행해 보지는 못했다.**
  대신 스크립트의 결과물(이 폴더와 `data/catalog/`)과 스크립트 안의 검사 조건(223개 고유 ID·이름, 135계열, 기존 222개 매핑 불변 등)을
  `validation.txt`와 Builder `catalog` 검사(종료 코드 0)로 확인했다. 원본 ZIP을 받으면 출력 TSV를 `sha256sum`으로 비교하면 된다.
- **DB 반영**: `db/rebuild-dump.sh`가 기존 덤프 복원 → Flyway → `catalog --apply` 2회(두 번째 변경 0) → 덤프를 한 번에 한다.
  2026-12-13 실행 결과는 위 표 ⑥과 같다.

## 3. 파일

| 파일 | 내용 |
|---|---|
| `CATALOG_REVIEW.md` | 대분류·계열별 전수 검수표(기본 노출·가중치·펼치기·검색 전용) |
| `existing_menu_audit.tsv` | 기존 DB 메뉴 726개의 처리 결정(id, 키, 이름, 원래 분류, 출처, 결정) |
| `family_review.tsv` | 계열별 검토 메모 |
| `build_catalog_v031.py` | v0.3 → v0.3.1 변경 적용·검증 스크립트 |
| `change_audit.tsv`, `prior_v03_change_audit.tsv`, `prior_v02_change_audit.tsv` | 버전별 변경 기록(필드, 전후 값, 이유) |
| `catalog_summary.tsv`, `validation.txt` | 집계와 검증 통과 기록 |
| `image_worklist.tsv` | 사진 확보 목록. `APPROVED`(확보, 출처·라이선스 기록) / `USER_PROVIDED`(팀원 제공, 출처 확인 필요) / `UNSECURED`(미확보) |
| `IMAGE_CREDITS.md` | 확보한 음식 사진의 저작자 표시·라이선스·원본 링크 |
| `NEXT_POLICY.md` | 다음 버전 정책 메모(마지막 절 우선) |
| `ALIAS_AND_SEARCH_REVIEW.md` | 누락 별칭 7개와 영어 이름 검색 검토(다음 카탈로그 버전 후보) |
