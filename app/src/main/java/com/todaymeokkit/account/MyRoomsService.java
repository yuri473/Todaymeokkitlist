package com.todaymeokkit.account;

import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 기록 (명세 §3): 진행 중 방 먼저(현재 방장 표시), 완료 방은 제목·날짜·최종 메뉴. */
@Service
public class MyRoomsService {
    public record ActiveRoom(String code, String title, String state, boolean host) {}
    /** finalMenu: 결과 한 줄 이름(복수 결과는 " · "로 연결, 미결정은 null). resultType: RoomResults.Type. */
    public record PastRoom(String code, String title, java.time.Instant closedAt, String finalMenu,
                           String finalMenuEn, String closeReason, String resultType,
                           List<com.todaymeokkit.service.RoomResults.Item> items) {}
    public record History(List<ActiveRoom> active, List<PastRoom> past) {}

    private final ParticipantRepository participants;
    private final BattleRoomRepository rooms;
    private final com.todaymeokkit.service.RoomResults results;

    public MyRoomsService(ParticipantRepository participants, BattleRoomRepository rooms,
                          com.todaymeokkit.service.RoomResults results) {
        this.participants = participants;
        this.rooms = rooms;
        this.results = results;
    }

    @Transactional(readOnly = true)
    public History history(Long userId) {
        List<ActiveRoom> active = new ArrayList<>();
        List<PastRoom> past = new ArrayList<>();
        List<BattleRoom> mine = new ArrayList<>();
        List<Participant> seats = participants.findActiveByUserId(userId);
        for (Participant p : seats) rooms.findById(p.getRoomId()).ifPresent(mine::add);
        mine.sort(Comparator.comparing(BattleRoom::getLastActivityAt).reversed());

        for (BattleRoom r : mine) {
            Participant seat = seats.stream().filter(p -> p.getRoomId().equals(r.getId())).findFirst().orElseThrow();
            if (r.getState() != RoomState.CLOSED) {
                active.add(new ActiveRoom(r.getCode(), r.getTitle(), r.getState().name(), r.isHost(seat)));
            } else {
                var result = results.of(r).orElseThrow();
                past.add(new PastRoom(r.getCode(), r.getTitle(), r.getClosedAt(),
                        result.label(false), result.label(true), r.getCloseReason(), result.type().name(),
                        result.items()));
            }
        }
        past.sort(Comparator.comparing(PastRoom::closedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return new History(active, past);
    }
}
