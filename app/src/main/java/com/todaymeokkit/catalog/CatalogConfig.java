package com.todaymeokkit.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * CatalogQuery 구현 선택 (docs/CONTRACT.md §3.4). 기본값은 없음(빈을 만들지 않음).
 * - app.catalog.source=tsv: 저장소 TSV를 읽는 개발·테스트용 구현. 명시적으로 켤 때만 등록된다.
 * - app.catalog.source=db : 데이터 담당이 추가할 운영 구현 (Builder가 반영한 DB를 읽음).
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
}
