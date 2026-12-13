package com.todaymeokkit.repository;

import com.todaymeokkit.domain.Menu;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MenuRepository extends JpaRepository<Menu, Long> {
    List<Menu> findByDefaultPositionNotNullOrderByDefaultPosition();

    Optional<Menu> findByCanonicalKey(String canonicalKey);

    List<Menu> findByCanonicalKeyIn(Collection<String> canonicalKeys);

    /**
     * 카탈로그 구현이 없을 때(app.catalog.source=none)의 이름 연결: 별칭 → 정식 키 순, 활성 메뉴만.
     * 서비스 코드는 이 메서드를 직접 쓰지 말고 MenuCatalog.resolve를 쓴다.
     */
    @Query(value = """
            select m.* from menu m left join menu_alias a on a.menu_id = m.id and a.alias_key = :key
            where m.active and (a.alias_key is not null or m.canonical_key = :key)
            order by a.alias_key is null limit 1
            """, nativeQuery = true)
    Optional<Menu> findActiveByKey(@Param("key") String key);

    /**
     * 카탈로그 구현이 없을 때의 이름 검색: 정규화 키·한국어명·영어명·별칭 부분 일치, 활성·검색 허용 메뉴만.
     * 서비스 코드는 이 메서드를 직접 쓰지 말고 MenuCatalog.search를 쓴다.
     */
    @Query(value = """
            select distinct m.* from menu m left join menu_alias a on a.menu_id = m.id
            where m.active and m.search_eligible
              and (m.canonical_key like concat('%', :q, '%') or m.name like concat('%', :q, '%')
                   or lower(m.name_en) like concat('%', :q, '%') or a.alias_key like concat('%', :q, '%'))
            order by m.default_position is null, m.default_position, m.name
            """, nativeQuery = true)
    List<Menu> searchActive(@Param("q") String q, Pageable pageable);
}
