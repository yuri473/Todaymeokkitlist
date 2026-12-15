-- 카탈로그를 DB에서 다시 읽었을 때 TSV와 행 순서·원본 값까지 같도록 보완한다 (docs/CONTRACT.md §2, §3.4).
-- 순서는 고정 계열 표시 순서, 이유 표시 순서, 별칭·특징 사전 순서 등 화면과 추천 결과에 영향을 준다.
-- 데이터는 Menu Data Builder의 catalog 명령이 채운다. 기존 행은 바꾸지 않는다.

ALTER TABLE menu
 ADD COLUMN catalog_order SMALLINT NULL,                 -- menu_catalog.tsv 행 순서 (1부터)
 ADD COLUMN legacy_db_id BIGINT NULL,                    -- 카탈로그 작성 당시 기록한 DB id (매핑 검증 기록, 연결에 쓰지 않음)
 ADD COLUMN catalog_source_ref VARCHAR(255) NULL,        -- 카탈로그의 source_ref (menu.source_ref는 행을 만든 출처라 따로 둔다)
 ADD CONSTRAINT uk_menu_catalog_order UNIQUE (catalog_order);

ALTER TABLE menu_family ADD COLUMN display_order SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE feature_tag ADD COLUMN display_order SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE tag_relation ADD COLUMN display_order SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE reason ADD COLUMN display_order SMALLINT NOT NULL DEFAULT 0;

-- 별칭: catalog_order = menu_alias_suggestions.tsv 행 순서,
-- catalog_added = Builder가 새로 넣은 별칭(TRUE)인지, 원래 있던 별칭에 카탈로그 상태만 붙였는지(FALSE)
ALTER TABLE menu_alias
 ADD COLUMN catalog_order SMALLINT NULL,
 ADD COLUMN catalog_added BOOLEAN NOT NULL DEFAULT FALSE;
