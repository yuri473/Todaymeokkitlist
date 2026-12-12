package com.todaymeokkit.catalog;

import com.todaymeokkit.catalog.CatalogSnapshot.Alias;
import com.todaymeokkit.catalog.CatalogSnapshot.ExpandCandidate;
import com.todaymeokkit.catalog.CatalogSnapshot.Family;
import com.todaymeokkit.catalog.CatalogSnapshot.Menu;
import com.todaymeokkit.domain.MenuKeys;
import java.util.*;

/**
 * 메모리 사본(CatalogSnapshot) 위에서 동작하는 CatalogQuery.
 * TSV에서 읽은 사본(개발·테스트용)과 DB에서 읽은 사본(운영용) 모두 이 클래스로 감싼다.
 */
public class SnapshotCatalogQuery implements CatalogQuery {
    private final CatalogSnapshot snapshot;
    /** 검색 키(공백 제거 정규화) → 메뉴. 이름과 별칭 모두. */
    private final Map<String, Menu> exact = new HashMap<>();
    private final List<Map.Entry<String, Menu>> searchKeys = new ArrayList<>();

    public SnapshotCatalogQuery(CatalogSnapshot snapshot) {
        this.snapshot = snapshot;
        for (Menu m : snapshot.menus()) addKey(m.nameKo(), m);
        for (Alias a : snapshot.aliases()) addKey(a.alias(), snapshot.menu(a.canonicalKey()).orElseThrow());
    }

    private void addKey(String text, Menu menu) {
        String key = searchKey(text);
        exact.putIfAbsent(key, menu);
        searchKeys.add(Map.entry(key, menu));
    }

    static String searchKey(String text) {
        return MenuKeys.normalize(text).replace(" ", "");
    }

    @Override public CatalogSnapshot snapshot() { return snapshot; }

    @Override public Optional<Menu> menu(String canonicalKey) { return snapshot.menu(canonicalKey); }

    @Override public Optional<Family> family(String familyKey) { return snapshot.family(familyKey); }

    @Override
    public List<Menu> activeMenus() {
        return snapshot.menus().stream().filter(Menu::active).toList();
    }

    @Override
    public List<Family> fixedFamilies(DisplayCategory category) {
        return gridFamilies(category).stream().filter(Family::fixed).toList();
    }

    @Override
    public List<Family> gridFamilies(DisplayCategory category) {
        return snapshot.families().stream()
                .filter(f -> f.displayCategory() == category && f.gridAvailable())
                .filter(f -> !gridVariants(f.familyKey()).isEmpty())
                .toList();
    }

    @Override
    public List<Menu> gridVariants(String familyKey) {
        return snapshot.familyMenus(familyKey).stream()
                .filter(m -> m.active() && m.gridEligible() && m.variantWeight() > 0)
                .toList();
    }

    @Override
    public List<Menu> expandOptions(String familyKey) {
        if (snapshot.family(familyKey).map(f -> !f.expandEnabled()).orElse(true)) return List.of();
        return snapshot.expandCandidates().stream()
                .filter(e -> e.familyKey().equals(familyKey))
                .sorted(Comparator.comparingInt(ExpandCandidate::displayOrder))
                .map(e -> snapshot.menu(e.canonicalKey()).orElseThrow())
                .filter(Menu::active)
                .toList();
    }

    @Override
    public List<Menu> search(String query, int limit) {
        if (query == null || query.isBlank() || limit <= 0) return List.of();
        String q = searchKey(query);
        Map<Menu, Integer> best = new LinkedHashMap<>();
        for (Map.Entry<String, Menu> e : searchKeys) {
            Menu m = e.getValue();
            if (!m.active() || !m.searchEligible()) continue;
            int rank = e.getKey().equals(q) ? 0 : e.getKey().startsWith(q) ? 1 : e.getKey().contains(q) ? 2 : -1;
            if (rank >= 0) best.merge(m, rank, Math::min);
        }
        return best.entrySet().stream()
                .sorted(Map.Entry.<Menu, Integer>comparingByValue()
                        .thenComparing(e -> e.getKey().nameKo())
                        .thenComparing(e -> e.getKey().canonicalKey()))
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    @Override
    public Optional<Menu> resolve(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        return Optional.ofNullable(exact.get(searchKey(name))).filter(Menu::active);
    }
}
