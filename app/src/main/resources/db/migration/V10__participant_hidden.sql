-- 내 기록 개인 숨김 (명세 §11.4): 자기 목록·캘린더·개인 CSV에서만 뺀다. 공유 원본과 다른 사람 기록은 그대로다.
ALTER TABLE participant ADD COLUMN hidden_at DATETIME(6) NULL;
