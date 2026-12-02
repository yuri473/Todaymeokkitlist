package com.todaymeokkit.service;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.BattleRoomRepository;
import com.todaymeokkit.repository.ParticipantRepository;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** 방 조회·잠금과 참여자/방장 권한 검사 (서비스 공용). */
@Component
public class RoomAccess {
    private final BattleRoomRepository rooms;
    private final ParticipantRepository participants;

    public RoomAccess(BattleRoomRepository rooms, ParticipantRepository participants) {
        this.rooms = rooms;
        this.participants = participants;
    }

    public BattleRoom find(String code) {
        if (!RoomCode.isValid(code)) throw notFound();
        return rooms.findByCode(code).orElseThrow(RoomAccess::notFound);
    }

    /** SELECT ... FOR UPDATE. 방·참여·제출·결과 변경 전에 반드시 호출한다. */
    public BattleRoom lock(String code) {
        if (!RoomCode.isValid(code)) throw notFound();
        return rooms.findByCodeForUpdate(code).orElseThrow(RoomAccess::notFound);
    }

    public Optional<Participant> seat(BattleRoom room, Actor actor) {
        if (actor == null) return Optional.empty();
        Optional<Participant> seat = Optional.empty();
        if (actor.userId() != null) seat = participants.findByRoomIdAndUserId(room.getId(), actor.userId());
        else if (actor.guestId() != null) seat = participants.findByRoomIdAndGuestId(room.getId(), actor.guestId());
        return seat.filter(Participant::isActive);
    }

    public Participant requireSeat(BattleRoom room, Actor actor) {
        return seat(room, actor).orElseThrow(() -> room.getState() == RoomState.CLOSED
                ? new ApiException(HttpStatus.CONFLICT, "ROOM_CLOSED", "이미 끝난 방이에요.")
                : new ApiException(HttpStatus.UNAUTHORIZED, "PARTICIPATION_REQUIRED", "먼저 방에 입장해 주세요."));
    }

    public Participant requireHost(BattleRoom room, Actor actor) {
        Participant me = requireSeat(room, actor);
        if (!room.isHost(me)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "HOST_ONLY", "방장만 할 수 있어요.");
        }
        return me;
    }

    public static void requireState(BattleRoom room, RoomState expected) {
        if (room.getState() != expected) {
            throw new ApiException(HttpStatus.CONFLICT, "STATE_CHANGED", "방 상태가 바뀌었어요. 새로고침해 주세요.");
        }
    }

    public static void checkVersion(BattleRoom room, Integer stateVersion) {
        if (stateVersion != null && stateVersion != room.getStateVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "STATE_CHANGED", "방 상태가 바뀌었어요. 새로고침해 주세요.");
        }
    }

    public static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", message, Map.of(field, message));
    }

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "방을 찾을 수 없어요. 링크나 코드를 확인해 주세요.");
    }
}
