-- 방별 기본 그리드 (명세 §6.4, §6.5). 방 생성 때 한 번 정한 카드와 펼치기 후보를 room_menu에 스냅샷으로 남긴다.
-- room_grid_item(V4)은 menu·menu_family 외래키 때문에 카탈로그가 DB에 반영되기 전(tsv 모드)에는 쓸 수 없어서,
-- 투표가 이미 참조하는 room_menu에 계열·대분류·칸 번호를 함께 저장한다. 기존 행은 모두 NULL(과거 기록 그대로).
-- 번호: feature/data-catalog(#10)이 V5를 쓴다. main 병합 순서에 따라 병합 직전에 다음 빈 번호로 바꾼다(CONTRACT §7).
ALTER TABLE room_menu
  ADD COLUMN family_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NULL,
  ADD COLUMN display_category VARCHAR(20) NULL,
  ADD COLUMN grid_slot SMALLINT NULL CHECK (grid_slot BETWEEN 1 AND 12),
  ADD COLUMN fixed_family BOOLEAN NULL,
  ADD COLUMN expand_order SMALLINT NULL CHECK (expand_order BETWEEN 1 AND 9),
  ADD UNIQUE KEY uq_room_menu_grid_slot (room_id, display_category, grid_slot);
