-- 모임 초대 링크 24시간 만료 (UX V4 §6, 승인된 정책 변경).
-- 발급 시각을 알 수 없는 기존 링크는 만료 시각이 없으므로 쓸 수 없다. 모임장이 새 링크를 만들면 된다.
ALTER TABLE menu_group ADD COLUMN invite_expires_at DATETIME(6) NULL;
