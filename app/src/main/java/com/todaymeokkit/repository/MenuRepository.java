package com.todaymeokkit.repository;

import com.todaymeokkit.domain.Menu;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MenuRepository extends JpaRepository<Menu, Long> {
    List<Menu> findByDefaultPositionNotNullOrderByDefaultPosition();

    Optional<Menu> findByCanonicalKey(String canonicalKey);

    /** 승인된 별칭(menu_alias)으로 정식 메뉴를 찾는다. */
    @Query(value = "select m.* from menu m join menu_alias a on a.menu_id = m.id where a.alias_key = :key",
           nativeQuery = true)
    Optional<Menu> findByAliasKey(@Param("key") String key);

    /** 카탈로그 이름 검색: 정규화 키·한국어명·영어명·별칭 부분 일치. */
    @Query(value = """
            select distinct m.* from menu m left join menu_alias a on a.menu_id = m.id
            where m.canonical_key like concat('%', :q, '%') or m.name like concat('%', :q, '%')
               or lower(m.name_en) like concat('%', :q, '%') or a.alias_key like concat('%', :q, '%')
            order by m.default_position is null, m.default_position, m.name
            """, nativeQuery = true)
    List<Menu> search(@Param("q") String q, Pageable pageable);
}
