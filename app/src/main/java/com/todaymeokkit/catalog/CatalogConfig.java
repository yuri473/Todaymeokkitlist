package com.todaymeokkit.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * CatalogQuery 구현 선택 (docs/CONTRACT.md §3.4). 기본값은 없음(빈을 만들지 않음).
 * - app.catalog.source=tsv: 저장소 TSV를 읽는 개발·테스트용 구현. 명시적으로 켤 때만 등록된다.
 * - app.catalog.source=db : 운영 구현. Menu Data Builder의 catalog --apply가 반영한 DB를 시작할 때 한 번 읽는다
 *   (카탈로그를 다시 반영하면 앱을 재시작). 카탈로그가 비어 있으면 시작하지 않는다.
 * 두 구현은 같은 인터페이스·DTO(CatalogSnapshot 레코드)를 쓰고 같은 계약 테스트(CatalogQueryContract)를 통과해야 한다.
 */
@Configuration
public class CatalogConfig {
    private static final Logger log = LoggerFactory.getLogger(CatalogConfig.class);

    @Bean
    @ConditionalOnProperty(name = "app.catalog.source", havingValue = "tsv")
    CatalogQuery tsvCatalogQuery() {
        log.warn("app.catalog.source=tsv: 개발·테스트용 TSV 카탈로그를 사용합니다. 운영에서는 db를 쓰세요.");
        return new SnapshotCatalogQuery(TsvCatalogReader.fromClasspath("catalog"));
    }

    @Bean
    @ConditionalOnProperty(name = "app.catalog.source", havingValue = "db")
    CatalogQuery dbCatalogQuery(JdbcTemplate jdbc) {
        CatalogSnapshot snapshot = JdbcCatalogReader.read(jdbc);
        log.info("음식 카탈로그 {}: DB에서 메뉴 {}개를 읽었습니다.", snapshot.rows().version(), snapshot.rows().menus().size());
        return new SnapshotCatalogQuery(snapshot);
    }
}
