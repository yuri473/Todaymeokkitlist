package com.todaymeokkit.catalog;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * CatalogQuery 구현 선택 (docs/CONTRACT.md §3).
 * app.catalog.source=tsv(기본): 저장소의 data/catalog TSV를 읽는다. DB 반영 전에도 서비스 개발이 가능하다.
 * 데이터 담당이 DB 구현을 추가하면 app.catalog.source=db로 바꾼다. 서비스 코드는 바뀌지 않는다.
 */
@Configuration
public class CatalogConfig {

    @Bean
    @ConditionalOnProperty(name = "app.catalog.source", havingValue = "tsv", matchIfMissing = true)
    CatalogQuery tsvCatalogQuery() {
        return new SnapshotCatalogQuery(TsvCatalogReader.fromClasspath("catalog"));
    }
}
