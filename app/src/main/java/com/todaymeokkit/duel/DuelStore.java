package com.todaymeokkit.duel;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.domain.RoomCode;
import com.todaymeokkit.service.GameRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * 메뉴 배틀 방 저장소: 서버 메모리만 쓰고 DB에 저장하지 않는다 (docs/CONTRACT.md §9.1).
 * 서버를 다시 켜면 방은 사라지고 "방이 없어요" 안내가 나간다. 마지막 활동 뒤 2시간이 지나면 정리한다.
 */
@Component
public class DuelStore {
    public static final int MAX_ROOMS = 200;
    static final Duration IDLE = Duration.ofHours(2);

    private final ConcurrentMap<String, DuelRoom> rooms = new ConcurrentHashMap<>();
    private final GameRandom random;
    private final Clock clock;

    public DuelStore(GameRandom random, Clock clock) {
        this.random = random;
        this.clock = clock;
    }

    DuelRoom create() {
        sweep();
        if (rooms.size() >= MAX_ROOMS) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DUEL_CAPACITY", "지금은 배틀방이 너무 많아요. 잠시 후 다시 만들어 주세요.");
        }
        while (true) {
            String code = RoomCode.generate();
            DuelRoom room = new DuelRoom(code, random, Instant.now(clock));
            if (rooms.putIfAbsent(code, room) == null) return room;
        }
    }

    Optional<DuelRoom> find(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(rooms.get(code));
    }

    void remove(DuelRoom room) {
        rooms.remove(room.code(), room);
    }

    /** 오래된 방과 빈 방을 지운다. 스케줄러가 1분마다 부르고, 방을 만들 때도 부른다. */
    public int sweep() {
        Instant limit = Instant.now(clock).minus(IDLE);
        int before = rooms.size();
        rooms.values().removeIf(r -> r.isEmpty() || r.lastActivity().isBefore(limit));
        return before - rooms.size();
    }

    int size() { return rooms.size(); }

    /** 살아 있는 방들이 후보 사진으로 쓰는 번호. */
    public java.util.List<String> photoIds() {
        return rooms.values().stream().flatMap(r -> r.photoIds().stream()).toList();
    }

    /** 테스트용: 모든 방을 지운다. */
    public void clear() { rooms.clear(); }
}
