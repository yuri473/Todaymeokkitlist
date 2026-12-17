package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.domain.RoomMenu;
import java.util.Locale;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 계열로 결정될 때 보여 줄 이름 (명세 §9.2-5: 유효 세부 메뉴가 여럿이면 계열명, 하나면 그 메뉴명).
 * 카탈로그 계열표에는 한국어 이름만 있으므로 영어 이름은 계열 키(pizza, kimchi_jjigae)를 읽기 좋게 바꿔 쓴다.
 * 카탈로그가 없거나(source=none) 계열이 없는 메뉴는 대표 메뉴 이름을 그대로 쓴다.
 */
@Component
public class FamilyNames {
    private final ObjectProvider<CatalogQuery> catalog;

    public FamilyNames(ObjectProvider<CatalogQuery> catalog) {
        this.catalog = catalog;
    }

    public record Name(String ko, String en) {}

    public Name of(String familyKey, boolean single, RoomMenu representative) {
        Name menu = new Name(representative.getName(), representative.getNameEn());
        if (single || familyKey == null || familyKey.startsWith(CatalogQuery.CUSTOM_FAMILY_PREFIX)) return menu;
        CatalogQuery q = catalog.getIfAvailable();
        if (q == null) return menu;
        return q.family(familyKey).map(f -> new Name(f.nameKo(), english(familyKey))).orElse(menu);
    }

    static String english(String key) {
        String words = key.replace('_', ' ').trim();
        return words.isEmpty() ? key : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
    }
}
