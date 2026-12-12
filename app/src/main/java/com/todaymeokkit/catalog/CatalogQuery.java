package com.todaymeokkit.catalog;

import com.todaymeokkit.catalog.CatalogSnapshot.Family;
import com.todaymeokkit.catalog.CatalogSnapshot.Menu;
import java.util.List;
import java.util.Optional;

/**
 * 서비스 코드가 음식 카탈로그를 읽는 유일한 통로 (docs/CONTRACT.md §3).
 * 서비스 담당은 이 인터페이스만 쓰고, 데이터 담당은 구현(TSV → DB)을 바꾼다.
 * 메뉴 식별은 canonical_key, 계열 식별은 family_key. 모든 결과는 불변이며 같은 입력에 같은 순서를 돌려준다.
 * 랜덤 선택(고정 3 + 랜덤 9, 세부 메뉴 가중 추첨)은 서비스 로직이 하고, 여기서는 후보만 준다.
 */
public interface CatalogQuery {

    /** 특징·이유·관계·정책까지 포함한 전체 데이터 (추천 알고리즘 이식용). */
    CatalogSnapshot snapshot();

    /** 카탈로그 버전 (예: v0.3.1). */
    default String version() { return snapshot().version(); }

    Optional<Menu> menu(String canonicalKey);

    Optional<Family> family(String familyKey);

    /** 매 방 고정 노출 계열 3개 (menu_families.tsv 순서). */
    List<Family> fixedFamilies(DisplayCategory category);

    /** 기본 그리드에 올릴 수 있는 계열 (고정 포함): 노출 허용이고 노출 가능한 활성 세부 메뉴가 하나 이상. */
    List<Family> gridFamilies(DisplayCategory category);

    /** 계열 안에서 기본 그리드에 보여 줄 수 있는 세부 메뉴와 가중치(variantWeight > 0). */
    List<Menu> gridVariants(String familyKey);

    /** 펼치기 화면의 세부 메뉴 (expand_candidates.tsv 순서). 펼침 계열이 아니면 빈 목록. */
    List<Menu> expandOptions(String familyKey);

    /** 이름·별칭 검색 (활성, 검색 허용). 공백 무시. 정확히 일치 → 앞부분 일치 → 포함 순, 같으면 이름순. */
    List<Menu> search(String query, int limit);

    /** 이름 또는 별칭이 정확히 같은 메뉴 (공백 무시). 직접 입력을 카탈로그 메뉴로 연결할 때 쓴다. */
    Optional<Menu> resolve(String name);
}
