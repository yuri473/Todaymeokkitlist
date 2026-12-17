package com.todaymeokkit.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.catalog.SnapshotCatalogQuery;
import com.todaymeokkit.catalog.TsvCatalogReader;
import com.todaymeokkit.domain.MenuCategory;
import com.todaymeokkit.repository.MenuRepository;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

/**
 * MenuCatalog 단위 테스트 (DB 없음): 검색·연결 결과가 CatalogQuery 결과를 그대로 옮기는지.
 * menu 테이블은 비어 있다고 보고(카탈로그 반영 전), 외래키 menuId는 null이어야 한다.
 */
class MenuCatalogTest {
    private static final CatalogQuery CATALOG = new SnapshotCatalogQuery(TsvCatalogReader.fromClasspath("catalog"));

    /** 모든 조회가 비어 있는 MenuRepository (호출된 메서드만 의미가 있다). */
    private static MenuRepository emptyMenus() {
        return (MenuRepository) Proxy.newProxyInstance(MenuRepository.class.getClassLoader(),
                new Class<?>[]{MenuRepository.class}, (proxy, method, args) -> {
                    if (method.getReturnType() == Optional.class) return Optional.empty();
                    if (method.getReturnType() == List.class) return List.of();
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static MenuCatalog finder() {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("catalog", CATALOG);
        return new MenuCatalog(beans.getBeanProvider(CatalogQuery.class), emptyMenus());
    }

    @Test
    void searchKeepsCatalogOrderAndFields() {
        List<MenuCatalog.Found> found = finder().search("떡볶이", 10);
        List<CatalogSnapshot.Menu> expected = CATALOG.search("떡볶이", 10);
        assertThat(found).hasSameSizeAs(expected);
        for (int i = 0; i < found.size(); i++) {
            CatalogSnapshot.Menu m = expected.get(i);
            assertThat(found.get(i)).isEqualTo(
                    new MenuCatalog.Found(m.canonicalKey(), m.nameKo(), m.nameEn(), m.legacyCategory(), null, m.familyKey()));
        }
        assertThat(found.get(0).name()).isEqualTo("떡볶이"); // 정확히 일치가 먼저
    }

    @Test
    void searchRespectsLimitAndBlankQuery() {
        assertThat(finder().search("떡볶이", 2)).hasSize(2);
        assertThat(finder().search("  ", 10)).isEmpty();
        assertThat(finder().search(null, 10)).isEmpty();
        assertThat(finder().search("떡볶이", 0)).isEmpty();
    }

    @Test
    void resolveUsesNamesAndAliasesIgnoringSpaces() {
        MenuCatalog finder = finder();
        assertThat(finder.resolve("돈까스")).contains(
                new MenuCatalog.Found("돈가스", "돈가스", "Pork cutlet", MenuCategory.JAPANESE, null, "tonkatsu"));
        assertThat(finder.resolve("마라 샹궈")).get().extracting(MenuCatalog.Found::canonicalKey).isEqualTo("마라샹궈");
        assertThat(finder.resolve("우리집특제비빔국수")).isEmpty();
        assertThat(finder.resolve(" ")).isEmpty();
        assertThat(finder.resolve(null)).isEmpty();
    }

    @Test
    void renamedMenuKeepsExistingCanonicalKey() {
        // 이름이 바뀐 기존 메뉴(화면 이름 돼지갈비, 키 돼지갈비구이)는 기존 키로 연결된다 (CONTRACT §1)
        assertThat(finder().resolve("돼지갈비")).get().extracting(MenuCatalog.Found::canonicalKey).isEqualTo("돼지갈비구이");
    }
}
