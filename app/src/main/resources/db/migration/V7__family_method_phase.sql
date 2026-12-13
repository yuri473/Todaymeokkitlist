-- 최초 계열 동점의 결정 방식 투표 단계 (명세 §9.3). 기존 값은 그대로 두고 METHOD만 추가한다.
ALTER TABLE room_phase MODIFY kind ENUM('SUGGEST','VETO','MAJORITY','REASONS','RECOMMEND','METHOD') NOT NULL;
