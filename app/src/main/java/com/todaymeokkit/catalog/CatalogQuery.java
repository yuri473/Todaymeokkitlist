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

    /**
     * 카탈로그에 없는 방 한정 메뉴(직접 추가·CSV)의 계열 키 접두어 (명세 §9.2: 미매핑 직접 추가는 단독 계열).
     * 예: "custom:" + room_menu.name_key. 공용 카탈로그에는 등록하지 않는다.
     */
    String CUSTOM_FAMILY_PREFIX = "custom:";

    /** 기본 그리드 후보 한 계열: 계열 정보 + 가중 추첨에 쓸 세부 메뉴 전체(variantWeight > 0). */
    record GridFamily(Family family, List<Menu> variants) {}

    /** 특징·이유·관계·정책까지 포함한 전체 데이터 (추천 알고리즘 이식용). */
    CatalogSnapshot snapshot();

    /** 카탈로그 버전 (예: v0.3.1). */
    default String version() { return snapshot().version(); }

    Optional<Menu> menu(String canonicalKey);

    /** 카탈로그에 있고 활성인 메뉴만 true. 과거 기록의 메뉴가 지금 선택 가능한지 구분할 때 쓴다(명세 §8). */
    default boolean selectable(String canonicalKey) {
        return menu(canonicalKey).map(Menu::active).orElse(false);
    }

    /** 활성 메뉴 전체 (추천 알고리즘의 후보 풀, 카탈로그 순서). */
    List<Menu> activeMenus();

    Optional<Family> family(String familyKey);

    /** 매 방 고정 노출 계열 3개 (menu_families.tsv 순서). */
    List<Family> fixedFamilies(DisplayCategory category);

    /** 기본 그리드에 올릴 수 있는 계열 (고정 포함): 노출 허용이고 노출 가능한 활성 세부 메뉴가 하나 이상. */
    List<Family> gridFamilies(DisplayCategory category);

    /**
     * 대분류의 기본 그리드 후보 전체를 한 번에: 고정 계열 먼저(menu_families.tsv 순서), 그다음 나머지 계열.
     * 계열당 메뉴를 하나로 줄이지 않는다. 고정 3 + 유형 균형 랜덤 9, 노출 그룹 상한, 세부 메뉴 가중 추첨은
     * 서비스가 Family.fixed/selectionType/exposureGroup과 Menu.variantWeight로 한다.
     */
    default List<GridFamily> gridCandidates(DisplayCategory category) {
        List<Family> families = gridFamilies(category);
        return java.util.stream.Stream.concat(families.stream().filter(Family::fixed),
                        families.stream().filter(f -> !f.fixed()))
                .map(f -> new GridFamily(f, gridVariants(f.familyKey())))
                .toList();
    }

    /** 계열 안에서 기본 그리드에 보여 줄 수 있는 세부 메뉴와 가중치(variantWeight > 0). */
    List<Menu> gridVariants(String familyKey);

    /** 펼치기 화면의 세부 메뉴 (expand_candidates.tsv 순서). 펼침 계열이 아니면 빈 목록. */
    List<Menu> expandOptions(String familyKey);

    /** 이름·별칭 검색 (활성, 검색 허용). 공백 무시. 정확히 일치 → 앞부분 일치 → 포함 순, 같으면 이름순. */
    List<Menu> search(String query, int limit);

    /** 이름 또는 별칭이 정확히 같은 메뉴 (공백 무시). 직접 입력을 카탈로그 메뉴로 연결할 때 쓴다. */
    Optional<Menu> resolve(String name);
}
