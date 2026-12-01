-- 명세 §7 초기 스키마. utf8mb4 / InnoDB / MySQL 8.0.16+ (CHECK 지원)

CREATE TABLE app_user (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, username VARCHAR(24) NOT NULL UNIQUE,
 display_name VARCHAR(20) NOT NULL, password_hash VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE guest_identity (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, token_hash BINARY(32) NOT NULL UNIQUE,
 expires_at DATETIME(6) NOT NULL, claimed_by BIGINT,
 FOREIGN KEY (claimed_by) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 canonical_key VARCHAR(120) COLLATE utf8mb4_bin NOT NULL UNIQUE,
 name VARCHAR(60) NOT NULL, name_en VARCHAR(100), category VARCHAR(20) NOT NULL,
 allergen_status VARCHAR(10) NOT NULL DEFAULT 'UNKNOWN', allergen_tags JSON NOT NULL,
 source_ref VARCHAR(255) NOT NULL, default_position SMALLINT UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu_alias (
 alias_key VARCHAR(120) COLLATE utf8mb4_bin PRIMARY KEY, menu_id BIGINT NOT NULL,
 FOREIGN KEY(menu_id) REFERENCES menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE menu_group (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, owner_id BIGINT NOT NULL,
 name VARCHAR(40) NOT NULL, invite_hash BINARY(32) UNIQUE,
 FOREIGN KEY(owner_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE group_member (
 group_id BIGINT NOT NULL, user_id BIGINT NOT NULL, joined_at DATETIME(6) NOT NULL,
 PRIMARY KEY(group_id,user_id),
 FOREIGN KEY(group_id) REFERENCES menu_group(id), FOREIGN KEY(user_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE group_menu (
 group_id BIGINT NOT NULL, position SMALLINT NOT NULL CHECK(position BETWEEN 1 AND 20),
 menu_id BIGINT NOT NULL, PRIMARY KEY(group_id,position), UNIQUE(group_id,menu_id),
 FOREIGN KEY(group_id) REFERENCES menu_group(id), FOREIGN KEY(menu_id) REFERENCES menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE battle_room (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 code CHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
 group_id BIGINT, title VARCHAR(40) NOT NULL, host_participant_id BIGINT,
 state VARCHAR(24) NOT NULL, state_version INT NOT NULL DEFAULT 0,
 created_at DATETIME(6) NOT NULL, last_activity_at DATETIME(6) NOT NULL,
 phase_due_at DATETIME(6), closed_at DATETIME(6), close_reason VARCHAR(24),
 INDEX room_expiry(state,last_activity_at), INDEX room_timer(phase_due_at),
 INDEX group_history(group_id,closed_at),
 FOREIGN KEY(group_id) REFERENCES menu_group(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE participant (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL, user_id BIGINT,
 guest_id BIGINT, merged_into BIGINT, nickname VARCHAR(20) NOT NULL,
 joined_at DATETIME(6) NOT NULL, last_seen_at DATETIME(6) NOT NULL,
 UNIQUE(room_id,id), UNIQUE(room_id,user_id), UNIQUE(room_id,guest_id),
 CHECK ((user_id IS NULL) <> (guest_id IS NULL)),
 FOREIGN KEY(room_id) REFERENCES battle_room(id), FOREIGN KEY(user_id) REFERENCES app_user(id),
 FOREIGN KEY(guest_id) REFERENCES guest_identity(id),
 FOREIGN KEY(room_id,merged_into) REFERENCES participant(room_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE battle_room ADD FOREIGN KEY(id,host_participant_id) REFERENCES participant(room_id,id);

CREATE TABLE room_menu (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL, catalog_menu_id BIGINT,
 name_key VARCHAR(120) COLLATE utf8mb4_bin NOT NULL,
 name VARCHAR(60) NOT NULL, name_en VARCHAR(100), category VARCHAR(20) NOT NULL,
 origin ENUM('DEFAULT','GROUP','CSV','CATALOG','CUSTOM') NOT NULL, position SMALLINT NOT NULL,
 UNIQUE(room_id,id), UNIQUE(room_id,name_key), UNIQUE(room_id,position),
 FOREIGN KEY(room_id) REFERENCES battle_room(id), FOREIGN KEY(catalog_menu_id) REFERENCES menu(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE room_phase (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL,
 kind ENUM('SUGGEST','VETO','MAJORITY') NOT NULL, attempt INT NOT NULL,
 opened_at DATETIME(6) NOT NULL, closed_at DATETIME(6),
 candidates JSON NOT NULL, outcome JSON,
 UNIQUE(room_id,id), UNIQUE(room_id,kind,attempt),
 FOREIGN KEY(room_id) REFERENCES battle_room(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ballot (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, room_id BIGINT NOT NULL, phase_id BIGINT NOT NULL,
 participant_id BIGINT NOT NULL, submitted_at DATETIME(6) NOT NULL,
 nickname_snapshot VARCHAR(20) NOT NULL, payload JSON NOT NULL,
 UNIQUE(phase_id,participant_id),
 FOREIGN KEY(room_id,phase_id) REFERENCES room_phase(room_id,id),
 FOREIGN KEY(room_id,participant_id) REFERENCES participant(room_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE room_game (
 room_id BIGINT PRIMARY KEY, game_type VARCHAR(20), candidates JSON NOT NULL,
 support_deadline DATETIME(6) NOT NULL, start_at DATETIME(6),
 play_deadline DATETIME(6), result JSON,
 FOREIGN KEY(room_id) REFERENCES battle_room(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE game_player (
 room_id BIGINT NOT NULL, participant_id BIGINT NOT NULL, room_menu_id BIGINT NOT NULL,
 selected_at DATETIME(6) NOT NULL, ready_at DATETIME(6), counted_slot BOOLEAN NOT NULL DEFAULT FALSE,
 elapsed_ms INT CHECK(elapsed_ms BETWEEN 0 AND 10000), recorded_at DATETIME(6),
 PRIMARY KEY(room_id,participant_id),
 FOREIGN KEY(room_id) REFERENCES room_game(room_id),
 FOREIGN KEY(room_id,participant_id) REFERENCES participant(room_id,id),
 FOREIGN KEY(room_id,room_menu_id) REFERENCES room_menu(room_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE room_decision (
 room_id BIGINT PRIMARY KEY, room_menu_id BIGINT NOT NULL,
 method VARCHAR(24) NOT NULL, decided_at DATETIME(6) NOT NULL,
 FOREIGN KEY(room_id,room_menu_id) REFERENCES room_menu(room_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
