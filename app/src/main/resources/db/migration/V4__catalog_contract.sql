-- v1.1 공통 규격 (docs/CONTRACT.md §2): 음식 카탈로그 v0.3.1과 특징·이유 데이터(integration_lab v0.5)를
-- 손실 없이 담는 스키마. 이 마이그레이션은 구조만 만든다. 데이터는 Menu Data Builder의 catalog 명령이 채운다.
-- 기존 메뉴·별칭·방 기록은 그대로 두고, 지우지 않는다. 키 컬럼은 TSV의 영문 키를 그대로 쓴다(ascii_bin).

-- 메뉴 계열 (menu_families.tsv)
CREATE TABLE menu_family (
 family_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 name_ko VARCHAR(40) NOT NULL,
 display_category VARCHAR(20) NOT NULL,
 selection_type VARCHAR(20) NOT NULL,
 is_fixed BOOLEAN NOT NULL,
 exposure_group VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 grid_available BOOLEAN NOT NULL,
 expand_enabled BOOLEAN NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 카탈로그 메뉴 (menu_catalog.tsv). 기존 menu 행에 카탈로그 정보를 덧붙인다.
-- catalog_key가 NULL인 행은 카탈로그 밖의 메뉴(대표 20개 중 미사용, Builder 확장 메뉴 등)다.
-- category(5분류)는 기존 기록 호환용으로 유지하고, 화면 분류는 display_category(7분류)를 쓴다.
ALTER TABLE menu
 ADD COLUMN catalog_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 ADD COLUMN family_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 ADD COLUMN display_category VARCHAR(20) NULL,
 ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE,
 ADD COLUMN grid_eligible BOOLEAN NOT NULL DEFAULT FALSE,
 ADD COLUMN search_eligible BOOLEAN NOT NULL DEFAULT TRUE,
 ADD COLUMN expand_eligible BOOLEAN NOT NULL DEFAULT FALSE,
 ADD COLUMN expand_order SMALLINT NULL,
 ADD COLUMN variant_weight SMALLINT NOT NULL DEFAULT 0,
 ADD COLUMN exposure_group VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 ADD COLUMN mapping_status VARCHAR(20) NULL,
 ADD COLUMN original_category VARCHAR(20) NULL,
 ADD COLUMN image_status VARCHAR(20) NULL,
 ADD COLUMN image_note VARCHAR(200) NULL,
 ADD COLUMN feature_status VARCHAR(20) NULL,
 ADD COLUMN catalog_version VARCHAR(20) NULL,
 ADD CONSTRAINT uk_menu_catalog_key UNIQUE (catalog_key),
 ADD CONSTRAINT fk_menu_family FOREIGN KEY (family_key) REFERENCES menu_family(family_key);

-- 검색 별칭의 출처 (menu_alias_suggestions.tsv의 status). NULL이면 기존 Builder·기본 별칭.
ALTER TABLE menu_alias ADD COLUMN catalog_status VARCHAR(20) NULL;

-- 특징 사전 (feature_dictionary.tsv)
CREATE TABLE feature_tag (
 tag_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 category VARCHAR(20) NOT NULL,
 name_ko VARCHAR(40) NOT NULL,
 name_en VARCHAR(80) NOT NULL,
 kind VARCHAR(30) NOT NULL,
 review_status VARCHAR(60) NOT NULL,
 strict_avoidance_enabled BOOLEAN NOT NULL,
 strict_label_ko VARCHAR(40) NULL,
 strict_label_en VARCHAR(80) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 특징 관계 (tag_relations.tsv): IS_A는 상하위, RELATED·OPPOSITE_AXIS는 중복 판단용
CREATE TABLE tag_relation (
 from_tag VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 to_tag VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 relation ENUM('IS_A','RELATED','OPPOSITE_AXIS') NOT NULL,
 rule_note VARCHAR(255) NOT NULL,
 PRIMARY KEY (from_tag, to_tag, relation),
 FOREIGN KEY (from_tag) REFERENCES feature_tag(tag_id),
 FOREIGN KEY (to_tag) REFERENCES feature_tag(tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 메뉴별 특징 상태 (menu_features.tsv): 메뉴 × 특징 전체 행렬, 근거 포함
CREATE TABLE menu_feature (
 menu_id BIGINT NOT NULL,
 tag_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 state ENUM('TYPICAL_PRESENT','DERIVED_PRESENT','TYPICAL_ABSENT','UNKNOWN') NOT NULL,
 basis VARCHAR(255) NOT NULL,
 review_status VARCHAR(60) NOT NULL,
 PRIMARY KEY (menu_id, tag_id),
 FOREIGN KEY (menu_id) REFERENCES menu(id),
 FOREIGN KEY (tag_id) REFERENCES feature_tag(tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 메뉴별 운영 정책 (menu_feature_policy.tsv)
CREATE TABLE menu_feature_policy (
 menu_id BIGINT PRIMARY KEY,
 spicy_operational BOOLEAN NOT NULL,
 crustacean_prompt_eligible BOOLEAN NOT NULL,
 crustacean_recipe_variable BOOLEAN NOT NULL,
 eating_effort_prompt_candidate BOOLEAN NOT NULL,
 allergy_safety_verified BOOLEAN NOT NULL,
 odor_transfer_prompt_candidate BOOLEAN NOT NULL,
 self_cooking_prompt_candidate BOOLEAN NOT NULL,
 FOREIGN KEY (menu_id) REFERENCES menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 이유 사전 (reason_dictionary.tsv). tag_id가 없는 이유도 있다(최근에 먹었어요: RECENT_FAMILY).
CREATE TABLE reason (
 reason_id VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 tag_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 polarity ENUM('POSITIVE','NEGATIVE') NOT NULL,
 label_ko VARCHAR(40) NOT NULL,
 label_en VARCHAR(100) NOT NULL,
 generalize BOOLEAN NOT NULL,
 review_status VARCHAR(40) NOT NULL,
 effect_tag_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 effect_direction ENUM('PREFER','AVOID','RECENT_FAMILY') NOT NULL,
 effect_scope ENUM('FEATURE','ROOM_FAMILY') NOT NULL,
 FOREIGN KEY (tag_id) REFERENCES feature_tag(tag_id),
 FOREIGN KEY (effect_tag_id) REFERENCES feature_tag(tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 메뉴별 질문 가능한 이유와 표시 순서·조건 (menu_reason_options.tsv)
CREATE TABLE menu_reason_option (
 menu_id BIGINT NOT NULL,
 polarity ENUM('POSITIVE','NEGATIVE') NOT NULL,
 reason_id VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 display_order SMALLINT NOT NULL,
 review_status VARCHAR(40) NOT NULL,
 label_ko_override VARCHAR(40) NULL,
 label_en_override VARCHAR(100) NULL,
 strict_eligible BOOLEAN NOT NULL,
 veto_effect ENUM('NONE','DIRECT','CHECK') NOT NULL,
 veto_label_ko VARCHAR(40) NULL,
 veto_label_en VARCHAR(100) NULL,
 strict_label_ko VARCHAR(40) NULL,
 strict_label_en VARCHAR(100) NULL,
 strict_target_tag VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 priority_class ENUM('NORMAL','MEAL_DESIRE') NOT NULL,
 effect_tag_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
 effect_direction ENUM('PREFER','AVOID','RECENT_FAMILY') NOT NULL,
 effect_scope ENUM('FEATURE','ROOM_FAMILY') NOT NULL,
 PRIMARY KEY (menu_id, polarity, reason_id),
 UNIQUE (menu_id, polarity, display_order),
 FOREIGN KEY (menu_id) REFERENCES menu(id),
 FOREIGN KEY (reason_id) REFERENCES reason(reason_id),
 FOREIGN KEY (strict_target_tag) REFERENCES feature_tag(tag_id),
 FOREIGN KEY (effect_tag_id) REFERENCES feature_tag(tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 이유와 별개인 독립 체크 (menu_independent_options.tsv, 예: 갑각류 알레르기). 안전 검증 전 배포 금지(명세 §10).
CREATE TABLE menu_independent_option (
 menu_id BIGINT NOT NULL,
 option_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 label_ko VARCHAR(40) NOT NULL,
 label_en VARCHAR(100) NOT NULL,
 allowed_opinions SET('GENERAL_DISLIKE','ABSOLUTE_EXCLUDE') NOT NULL,
 requires_reason_id VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NULL,
 effect_tag_id VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 effect_direction VARCHAR(20) NOT NULL,
 scope VARCHAR(20) NOT NULL,
 default_checked BOOLEAN NOT NULL,
 safety_verified BOOLEAN NOT NULL,
 PRIMARY KEY (menu_id, option_id),
 FOREIGN KEY (menu_id) REFERENCES menu(id),
 FOREIGN KEY (requires_reason_id) REFERENCES reason(reason_id),
 FOREIGN KEY (effect_tag_id) REFERENCES feature_tag(tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 방마다 생성 시 한 번 확정하는 메뉴 노출 목록 (명세 §6.4). 새로고침·재접속에도 다시 뽑지 않는다.
-- 서비스 담당이 채운다. 메뉴 이름·사진은 menu에서 읽고, 방에 실제로 제안된 메뉴는 기존 room_menu를 쓴다.
CREATE TABLE room_grid_item (
 room_id BIGINT NOT NULL,
 display_category VARCHAR(20) NOT NULL,
 position SMALLINT NOT NULL CHECK (position BETWEEN 1 AND 12),
 family_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 menu_id BIGINT NOT NULL,
 fixed_family BOOLEAN NOT NULL,
 PRIMARY KEY (room_id, display_category, position),
 UNIQUE (room_id, family_key),
 FOREIGN KEY (room_id) REFERENCES battle_room(id),
 FOREIGN KEY (family_key) REFERENCES menu_family(family_key),
 FOREIGN KEY (menu_id) REFERENCES menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
