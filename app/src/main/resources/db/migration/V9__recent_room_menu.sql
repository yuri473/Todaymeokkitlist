-- 모임 방의 직전 상위 최대 3개 (명세 §8). 기존 값은 그대로 두고 RECENT만 추가한다.
ALTER TABLE room_menu MODIFY origin ENUM('DEFAULT','GROUP','CSV','CATALOG','CUSTOM','RECENT') NOT NULL;
