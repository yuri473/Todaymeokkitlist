package com.todaymeokkit.service;

import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.BattleRoom;
import com.todaymeokkit.domain.CloseReason;
import com.todaymeokkit.domain.RoomState;
import com.todaymeokkit.repository.BattleRoomRepository;
import com.todaymeokkit.repository.RoomPhaseRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시간에 따른 자동 전이 (명세 §4, §7).
 * 24시간 활동이 없으면 결정 없이 종료하고, 방식 투표·결선(30초)과 룰렛 연출 등 단계 기한을 진행한다. 1초 스케줄러와 요청 직전 검사를 함께 쓴다.
 * 독립 트랜잭션이라, 기한이 지난 뒤 들어온 요청이 실패하더라도 종료 전이는 커밋된다.
 */
@Service
public class RoomTimerService {
    private static final Logger log = LoggerFactory.getLogger(RoomTimerService.class);

    private final BattleRoomRepository rooms;
    private final RoomPhaseRepository phases;
    private final GameService games;
    private final VotingService voting;
    private final Clock clock;
    private final AppProperties props;

    public RoomTimerService(BattleRoomRepository rooms, RoomPhaseRepository phases, GameService games,
                            VotingService voting, Clock clock, AppProperties props) {
        this.voting = voting;
        this.games = games;
        this.rooms = rooms;
        this.phases = phases;
        this.clock = clock;
        this.props = props;
    }

    /** 요청 처리 전에 호출. 잠금 없이 먼저 확인하고, 만료일 때만 잠가서 종료한다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void applyDue(String code) {
        Instant now = Instant.now(clock);
        boolean maybeDue = rooms.findByCode(code)
                .filter(r -> r.getState() != RoomState.CLOSED && (isIdle(r, now) || isTimerDue(r, now)))
                .isPresent();
        if (!maybeDue) return;
        rooms.findByCodeForUpdate(code).ifPresent(r -> {
            expireIfIdle(r, now);
            // 연출 끝 → 종료처럼 한 번에 여러 기한이 지났을 수 있다
            for (int i = 0; i < 4 && r.getState() != RoomState.CLOSED && isTimerDue(r, now); i++) {
                if (VotingService.isTimedVote(r.getState())) voting.onDue(r, now);
                else games.onDue(r, now);
            }
        });
    }

    private static boolean isTimerDue(BattleRoom r, Instant now) {
        return r.getPhaseDueAt() != null && !r.getPhaseDueAt().isAfter(now);
    }

    private void expireIfIdle(BattleRoom room, Instant now) {
        if (room.getState() == RoomState.CLOSED || !isIdle(room, now)) return;
        phases.findFirstByRoomIdAndClosedAtIsNullOrderByIdDesc(room.getId())
                .ifPresent(ph -> ph.close("{\"aborted\":\"IDLE_TIMEOUT\"}", now));
        room.close(CloseReason.IDLE_TIMEOUT, now);
        log.info("room idle-closed code={}", room.getCode());
    }

    private boolean isIdle(BattleRoom room, Instant now) {
        return !room.getLastActivityAt().isAfter(now.minus(idleLimit()));
    }

    private Duration idleLimit() {
        return Duration.ofHours(props.room().idleHours());
    }

    /** 스케줄러용: 유휴 만료·타이머 기한 대상 코드. 처리는 코드마다 applyDue로 한다. */
    @Transactional(readOnly = true)
    public java.util.List<String> dueCodes() {
        Instant now = Instant.now(clock);
        java.util.LinkedHashSet<String> codes = new java.util.LinkedHashSet<>(rooms.findDueCodes(RoomState.CLOSED, now));
        codes.addAll(rooms.findIdleCodes(RoomState.CLOSED, now.minus(idleLimit())));
        return java.util.List.copyOf(codes);
    }
}
