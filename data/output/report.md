# Menu Data Builder 실행 리포트

- 입력 SHA-256: `57b7e6adb2b5e8bcce8713f55c8be067eb92915cfecee79f091aeb66b0613b16`
- 규칙 버전: `sha256:fc0b8601f3451d75`

## 원천 → 중간 CSV (adapt)

| 항목 | 값 |
|---|---|
| format | mfds-nutri-std |
| sourceFile | mfds-nutri-std.csv.gz |
| sourceSha256 | 385cd19f51442d81cefc06ea337cfc02f962398210f574228d5ce50bfd2e65da |
| sourceEncoding | UTF-8 |
| sourceColumns | 45 |
| sourceRows | 354831 |
| excludedProcessedFood | 335162 |
| keptFoodRows | 19669 |

## 정제 결과

| 항목 | 건수 |
|---|---:|
| 입력 행(음식) | 19669 |
| 제외(식사 메뉴 아님) | 10960 |
| 보류(검수 필요, 저장 안 함) | 57 |
| **최종 메뉴** | **723** |
| 병합된 추가 행 | 7929 |
| 비슷한 이름 참고(통합 안 함) | 176 |

검산: 19669 = 10960 + 57 + 723 + 7929 ✅

### 제외 사유

| 사유 | 행 |
|---|---:|
| BEVERAGE | 5831 |
| CONDIMENT | 25 |
| DESSERT_BAKERY | 3813 |
| SIDE_DISH | 1172 |
| SINGLE_INGREDIENT | 119 |

### 보류 사유

| 사유 | 행 |
|---|---:|
| NAME_NEEDS_REVIEW | 25 |
| UNCLASSIFIED | 32 |

### 분류별 메뉴 수

| 분류 | 메뉴 |
|---|---:|
| CHINESE | 34 |
| JAPANESE | 23 |
| KOREAN | 607 |
| OTHER | 27 |
| WESTERN | 32 |

## DB 반영 (성공)

| 항목 | 건수 |
|---|---:|
| 추가 | 706 |
| 수정 | 0 |
| 변경 없음 | 0 |
| 대표 20개와 일치(유지) | 17 |
| 별칭 추가 | 171 |
| 별칭 변경 없음 | 1 |
| 별칭 건너뜀 | 0 |

## 변환 전후 예시

| 원본 식품코드 | 원본 식품명 | 결과 | 처리 과정 |
|---|---|---|---|
| D104-198000000-0001 | 흑임자죽 | KOREAN · 흑임자죽 | 분류 KOREAN (p2 suffix:죽) → 메뉴 생성: 흑임자죽 |
| D404-198000000-0001 | 흑임자 죽 | KOREAN · 흑임자죽 | 분류 KOREAN (p2 suffix:죽) → 같은 키 '흑임자죽'로 병합 → 흑임자죽 |
| D501-052470000-0001 | 흑미밥_찹쌀 | 제외 SINGLE_INGREDIENT | 대표명 추출: '흑미밥_찹쌀' → '흑미밥' → 제외(SINGLE_INGREDIENT, 규칙 exact:흑미밥) |
| D306-303180000-0001 | 훠궈_소고기 | CHINESE · 훠궈 | 대표명 추출: '훠궈_소고기' → '훠궈' → 분류 CHINESE (p1 exact:훠궈) → 메뉴 생성: 훠궈 |
| D202-127000000-0014 | 효모빵_착한빵식통밀빵 | 제외 DESSERT_BAKERY | 대표명 추출: '효모빵_착한빵식통밀빵' → '효모빵' → 제외(DESSERT_BAKERY, 규칙 suffix:빵) |
| D314-662190000-0001 | 회무침_서대 | 제외 SIDE_DISH | 대표명 추출: '회무침_서대' → '회무침' → 제외(SIDE_DISH, 규칙 suffix:무침) |
| D401-051450000-0001 | 회덮밥_참치 | KOREAN · 회덮밥 | 대표명 추출: '회덮밥_참치' → '회덮밥' → 분류 KOREAN (p2 suffix:밥) → 같은 키 '회덮밥'로 병합 → 회덮밥 |
| D505-330000000-0001 | 홍합국(홍합탕) | KOREAN · 홍합탕 | 별칭: '홍합국(홍합탕)' → '홍합탕' → 분류 KOREAN (p2 suffix:탕) → 같은 키 '홍합탕'로 병합 → 홍합탕 |
| D220-753000000-0097 | 홍차_홍차 핫(HOT) | 제외 BEVERAGE | 대표명 추출: '홍차_홍차 핫(HOT)' → '홍차' → 제외(BEVERAGE, 규칙 suffix:홍차) |
| D402-145000000-0001 | 토스트(식빵) | 보류 NAME_NEEDS_REVIEW | 보류(NAME_NEEDS_REVIEW): 괄호·슬래시 병기 이름: 정식 표기를 정하지 않음 |
| D610-530000000-0001 | 콩나물잡채 | 보류 UNCLASSIFIED | 보류(UNCLASSIFIED): 분류 규칙에 맞지 않음(임의로 기타로 정하지 않음) |
| D218-707000000-0001 | 카레소스_치킨마크니 찍먹커리 | 제외 CONDIMENT | 대표명 추출: '카레소스_치킨마크니 찍먹커리' → '카레소스' → 제외(CONDIMENT, 규칙 contains:소스) |
