package com.todaymeokkit.account;

import com.todaymeokkit.domain.*;
import com.todaymeokkit.repository.*;
import com.todaymeokkit.service.VotingService;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 시 같은 브라우저의 게스트 활동을 계정으로 자동 가져온다 (명세 §3).
 *
 * <ul>
 *   <li>게스트 토큰 행 잠금 → claimed_by 설정으로 한 번만 적용</li>
 *   <li>방 ID 오름차순으로 방 행을 잠가 교착을 피한다</li>
 *   <li>방에 계정 자리가 없으면 게스트 자리의 신원을 계정으로 바꾸고,
 *       있으면 계정 자리를 대표로 두고 게스트 자리를 비활성화(merged_into)한다</li>
 *   <li>이미 집계한 단계의 스냅샷은 그대로, 진행 중 단계는 대표 자리당 최근 표 한 장만 센다(Tally)</li>
 *   <li>현재 방장인 게스트 자리가 합쳐지면 계정 자리가 이어받는다</li>
 *   <li>합친 뒤 전원 제출 상태면 즉시 마감한다</li>
 *   <li>하나라도 실패하면 전부 롤백하고 다음 로그인에서 다시 시도한다</li>
 * </ul>
 */
@Service
public class GuestImportService {
    private static final Logger log = LoggerFactory.getLogger(GuestImportService.class);

    private final GuestIdentityRepository guests;
    private final ParticipantRepository participants;
    private final BattleRoomRepository rooms;
    private final VotingService voting;
    private final Clock clock;

    public GuestImportService(GuestIdentityRepository guests, ParticipantRepository participants,
                              BattleRoomRepository rooms, VotingService voting, Clock clock) {
        this.guests = guests;
        this.participants = participants;
        this.rooms = rooms;
        this.voting = voting;
        this.clock = clock;
    }

    /** @return 가져온 고유 방 수. 이미 가져온 토큰이면 0. */
    @Transactional
    public int importGuest(Long guestId, Long userId) {
        Optional<GuestIdentity> locked = guests.findByIdForUpdate(guestId);
        if (locked.isEmpty() || locked.get().getClaimedBy() != null) return 0;
        GuestIdentity guest = locked.get();
        Instant now = Instant.now(clock);

        Set<Long> importedRooms = new LinkedHashSet<>();
        for (Participant seat : participants.findByGuestIdOrderByRoomIdAsc(guestId)) {
            if (!seat.isActive()) continue;
            BattleRoom room = rooms.findByIdForUpdate(seat.getRoomId()).orElseThrow();
            Optional<Participant> accountSeat = participants.findByRoomIdAndUserId(room.getId(), userId)
                    .filter(Participant::isActive);

            if (accountSeat.isEmpty()) {
                seat.convertToUser(userId);
                room.changeVersion();
            } else {
                Participant rep = accountSeat.get();
                seat.mergeInto(rep.getId());
                rep.seen(seat.getLastSeenAt());
                if (room.isHost(seat)) room.moveHostTo(rep.getId());
                else room.changeVersion();
            }
            participants.flush();
            if (room.getState() != RoomState.CLOSED) {
                voting.closeIfComplete(room, now); // 고정 인원이 줄어 전원 제출이 되었을 수 있다
            }
            importedRooms.add(room.getId());
        }
        guest.claim(userId); // 로그아웃 뒤 이 토큰으로 이전 방을 게스트로 열지 못한다
        log.info("guest import user={} rooms={}", userId, importedRooms.size());
        return importedRooms.size();
    }
}
