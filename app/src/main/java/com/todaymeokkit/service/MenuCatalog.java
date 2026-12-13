package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.domain.Menu;
import com.todaymeokkit.domain.MenuCategory;
import com.todaymeokkit.domain.MenuKeys;
import com.todaymeokkit.repository.MenuRepository;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * 메뉴 검색과 직접 입력 이름의 연결 (docs/CONTRACT.md §3.5).
 * 카탈로그는 CatalogQuery.search/resolve로만 읽는다. 찾은 메뉴의 canonical_key로 같은 DB의 menu 행을 찾아
 * room_menu.catalog_menu_id·group_menu.menu_id 외래키에 쓴다. 카탈로그 밖 이름은 찾지 못한 것으로 돌려주고,
 * 공용 menu 테이블에 새 행을 만들지 않는다.
 *
 * app.catalog.source=none(CatalogQuery 빈이 없음)일 때만 기존처럼 menu 테이블을 직접 조회한다(활성·검색 허용 메뉴만).
 * 데이터 담당의 db 구현이 기본값이 되면 이 대체 경로는 지운다.
 */
@Component
public class MenuCatalog {

    /**
     * 카탈로그에서 찾은 메뉴. 방 후보 스냅샷(room_menu)에 그대로 옮겨 적는 값이다.
     * menuId는 같은 DB의 menu.id이고, 카탈로그 반영 전이라 행이 없으면 null.
     */
    /** familyKey: 카탈로그 계열(family_id). 카탈로그가 없거나(source=none) 모르면 null. */
    public record Found(String canonicalKey, String name, String nameEn, MenuCategory category, Long menuId,
                        String familyKey) {}

    private final CatalogQuery catalog;
    private final MenuRepository menus;

    public MenuCatalog(ObjectProvider<CatalogQuery> catalog, MenuRepository menus) {
        this.catalog = catalog.getIfAvailable();
        this.menus = menus;
    }

    /** 이름·별칭 검색 (CatalogQuery.search 순서: 정확히 일치 → 앞부분 → 포함, 같으면 이름순). */
    public List<Found> search(String query, int limit) {
        List<Found> out = new ArrayList<>();
        if (query == null || query.isBlank() || limit <= 0) return out;
        if (catalog == null) {
            String q = escapeLike(MenuKeys.normalize(query));
            for (Menu m : menus.searchActive(q, PageRequest.of(0, limit))) out.add(fromRow(m));
            return out;
        }
        List<CatalogSnapshot.Menu> found = catalog.search(query, limit);
        if (found.isEmpty()) return out;
        List<String> keys = new ArrayList<>();
        for (CatalogSnapshot.Menu m : found) keys.add(m.canonicalKey());
        Map<String, Long> ids = new HashMap<>();
        for (Menu row : menus.findByCanonicalKeyIn(keys)) ids.put(row.getCanonicalKey(), row.getId());
        for (CatalogSnapshot.Menu m : found) out.add(fromCatalog(m, ids.get(m.canonicalKey())));
        return out;
    }

    /** 이름 또는 별칭이 카탈로그의 활성 메뉴와 정확히 같으면 그 메뉴 (CatalogQuery.resolve). */
    public Optional<Found> resolve(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        if (catalog == null) {
            return menus.findActiveByKey(MenuKeys.normalize(name)).map(MenuCatalog::fromRow);
        }
        Optional<CatalogSnapshot.Menu> found = catalog.resolve(name);
        if (found.isEmpty()) return Optional.empty();
        CatalogSnapshot.Menu m = found.get();
        Long id = menus.findByCanonicalKey(m.canonicalKey()).map(Menu::getId).orElse(null);
        return Optional.of(fromCatalog(m, id));
    }

    /** 표준 키의 카탈로그 계열. 모르면 null (그 메뉴는 집계 때 단독 계열이 된다). */
    public String familyKey(String canonicalKey) {
        if (catalog == null || canonicalKey == null) return null;
        return catalog.menu(canonicalKey).map(CatalogSnapshot.Menu::familyKey).orElse(null);
    }

    private static Found fromCatalog(CatalogSnapshot.Menu m, Long menuId) {
        return new Found(m.canonicalKey(), m.nameKo(), m.nameEn(), m.legacyCategory(), menuId, m.familyKey());
    }

    private static Found fromRow(Menu m) {
        return new Found(m.getCanonicalKey(), m.getName(), m.getNameEn(), m.getCategory(), m.getId(), null);
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
