-- 이전 투표 및 결과를 유지하면서 실패 후 추천 단계의 종류만 추가한다.
ALTER TABLE room_phase MODIFY kind ENUM('SUGGEST','VETO','MAJORITY','REASONS','RECOMMEND') NOT NULL;
