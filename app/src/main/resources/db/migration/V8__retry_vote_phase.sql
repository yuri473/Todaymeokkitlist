-- 최초 실패 후 재추천 여부 전원 투표 단계 (명세 §9.4). 기존 값은 그대로 두고 RETRY만 추가한다.
ALTER TABLE room_phase MODIFY kind ENUM('SUGGEST','VETO','MAJORITY','REASONS','RECOMMEND','METHOD','RETRY') NOT NULL;
