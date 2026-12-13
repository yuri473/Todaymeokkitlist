package com.todaymeokkit.duel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.duel.DuelRoom.Player;
import com.todaymeokkit.duel.DuelRules.Tap;
import com.todaymeokkit.support.ScriptedRandom;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 배틀방 흐름(design/b-screens D1~D8): 응원 → 종목 공개 → 준비 → 1회 기록 → 판정. */
class DuelRoomTest {
    private static final int FIVE = 0, REACTION = 1, TIMING = 2, NUMBERS = 3; // 남은 종목 목록에서의 위치
    private final ScriptedRandom random = new ScriptedRandom();
    private Instant now = Instant.parse("2026-12-13T03:00:00Z");
    private DuelRoom room;
    private Player a, b, c;

    @BeforeEach
    void setUp() {
        room = new DuelRoom("ABCD2345", random, now);
        a = room.join("민지", "tok-a", now);
        b = room.join("준호", "tok-b", now);
        c = room.join("수아", "tok-c", now);
    }

    /** 종목 선택 → 반응 신호(3000ms) → 숫자 배치(1~9 그대로) 순으로 난수를 쓴다. */
    private void script(int gameIndex) {
        random.script(gameIndex, 1000, 8, 7, 6, 5, 4, 3, 2, 1);
    }

    private void tick(long ms) { now = now.plusMillis(ms); }

    @SuppressWarnings("unchecked")
    private Map<String, Object> view(Player p) { return room.view(p, now); }

    private String phase() { return (String) view(a).get("phase"); }

    @SuppressWarnings("unchecked")
    private Map<String, Object> round() { return (Map<String, Object>) view(a).get("round"); }

    @SuppressWarnings("unchecked")
    private Map<String, Object> result() { return (Map<String, Object>) view(a).get("result"); }

    private void readyAll(Player... ps) {
        for (Player p : ps) room.ready(p, now);
        tick(3000); // 3·2·1
    }

    /** 시작 시각부터 ms 뒤에 한 번 누른 기록을 낸다. */
    private void play(Player p, double ms) {
        room.begin(p, now);
        tick((long) Math.ceil(ms) + 30);
        room.submit(p, List.of(new Tap(ms, 0)), now);
        tick(-((long) Math.ceil(ms) + 30));
    }

    private void giveUp(Player p) {
        room.begin(p, now);
        room.submit(p, List.of(), now);
    }

    @Test
    void cheersAreOnePerPersonAndZeroCheerCandidatesAreHidden() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, " 떡 볶이 ", null, now); // 같은 이름(공백 무시)은 같은 후보
        room.cheer(c, null, "피자", null, now);
        room.cheer(c, null, "치킨", null, now);   // 응원을 옮기면 피자는 0명 → 숨김
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cs = (List<Map<String, Object>>) view(a).get("candidates");
        assertThat(cs).extracting(m -> m.get("name"), m -> m.get("cheers"))
                .containsExactly(org.assertj.core.groups.Tuple.tuple("떡볶이", 2), org.assertj.core.groups.Tuple.tuple("치킨", 1));
        String hiddenPizza = "c5"; // p1~p3 다음 번호
        assertThatThrownBy(() -> room.cheer(a, hiddenPizza, null, null, now))
                .isInstanceOf(ApiException.class).hasFieldOrPropertyWithValue("code", "CANDIDATE_GONE");
    }

    @Test
    void startNeedsTwoCheersAndConfirmsEarlyClose() {
        room.cheer(a, null, "떡볶이", null, now);
        assertThatThrownBy(() -> room.start(a, false, now)).hasFieldOrPropertyWithValue("code", "DUEL_NOT_ENOUGH");
        room.cheer(b, null, "피자", null, now);
        assertThatThrownBy(() -> room.start(b, false, now)).hasFieldOrPropertyWithValue("code", "DUEL_HOST_ONLY");
        assertThatThrownBy(() -> room.start(a, false, now)).hasFieldOrPropertyWithValue("code", "DUEL_CONFIRM_EARLY")
                .hasFieldOrPropertyWithValue("fields", Map.of("waiting", "1"));
        script(FIVE);
        room.start(a, true, now);
        assertThat(phase()).isEqualTo("REVEAL");
        assertThat(round()).containsEntry("game", "FIVE_SECONDS").containsEntry("playerCount", 2);
        // 미준비자는 이번 판에 참여하지 않고, 시작 후에는 응원을 바꿀 수 없다
        assertThat(((Map<?, ?>) room.view(c, now).get("round")).get("mine")).isNull();
        assertThatThrownBy(() -> room.cheer(c, null, "피자", null, now)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> room.join("늦은사람", "tok-d", now)).hasFieldOrPropertyWithValue("code", "DUEL_STARTED");
    }

    @Test
    void sameMenuForEveryoneSkipsTheGame() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "떡볶이", null, now);
        room.cheer(c, null, "떡볶이", null, now);
        room.start(a, true, now);
        assertThat(phase()).isEqualTo("RESULT");
        assertThat(result()).containsEntry("type", "SAME_MENU").containsEntry("menu", "떡볶이");
        assertThat(view(a).get("played")).isNull();
    }

    @Test
    void bestIndividualRecordWinsEvenAgainstMoreCheers() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "떡볶이", null, now);
        room.cheer(c, null, "피자", null, now);
        script(FIVE);
        room.start(a, true, now);
        readyAll(a, b, c);
        play(a, 5300);
        play(b, 4800);
        assertThat(phase()).isEqualTo("PLAYING");
        play(c, 5030);
        assertThat(result()).containsEntry("type", "WIN").containsEntry("menu", "피자");
        @SuppressWarnings("unchecked")
        Map<String, Object> played = (Map<String, Object>) view(a).get("played");
        assertThat((List<Map<String, Object>>) played.get("rows")).extracting(r -> r.get("nickname"), r -> r.get("score"))
                .containsExactly(org.assertj.core.groups.Tuple.tuple("수아", 30L),
                        org.assertj.core.groups.Tuple.tuple("준호", 200L), org.assertj.core.groups.Tuple.tuple("민지", 300L));
    }

    @Test
    void oneChanceOnlyAndSubmitIsIdempotent() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "피자", null, now);
        script(FIVE);
        room.start(a, true, now);
        assertThatThrownBy(() -> room.begin(a, now)).hasFieldOrPropertyWithValue("code", "DUEL_NOT_PLAYING");
        readyAll(a, b);
        room.begin(a, now);
        assertThatThrownBy(() -> room.begin(a, now)).hasFieldOrPropertyWithValue("code", "DUEL_ATTEMPT_USED");
        tick(5100);
        room.submit(a, List.of(new Tap(5050, 0)), now);
        room.submit(a, List.of(new Tap(5000, 0)), now); // 다시 보내도 처음 기록 유지
        assertThat(round().get("mine")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP).containsEntry("score", 50L).containsEntry("submitted", true);
    }

    @Test
    void recordLongerThanRealElapsedTimeIsRejected() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "피자", null, now);
        script(FIVE);
        room.start(a, true, now);
        readyAll(a, b);
        room.begin(a, now);
        tick(1000); // 실제로는 1초만 지났는데 5초를 주장
        room.submit(a, List.of(new Tap(5000, 0)), now);
        play(b, 6000);
        assertThat(result()).containsEntry("type", "WIN").containsEntry("menu", "피자");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) ((Map<String, Object>) view(a).get("played")).get("rows");
        assertThat(rows.get(1)).containsEntry("nickname", "민지").containsEntry("rejected", true).containsEntry("score", null);
    }

    @Test
    void reactionSignalAndLayoutAreRevealedOnlyAtBegin() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "피자", null, now);
        script(NUMBERS);
        room.start(a, true, now);
        assertThat(view(a).toString()).doesNotContain("signal").doesNotContain("layout");
        readyAll(a, b);
        DuelRules.Params params = room.begin(a, now);
        assertThat(params.signalMs()).isEqualTo(3000);
        assertThat(params.layout()).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9);
    }

    @Test
    void tieOnDifferentMenusLeadsToRematchOnUnplayedGameThenUndecidedAfterTwo() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "피자", null, now);
        room.cheer(c, null, "치킨", null, now);
        script(FIVE);
        room.start(a, true, now);
        readyAll(a, b, c);
        play(a, 5100);
        play(b, 4900);
        play(c, 5500);
        assertThat(phase()).isEqualTo("TIE");
        assertThat((List<?>) view(a).get("tied")).hasSize(2);
        assertThatThrownBy(() -> room.rematch(c, now)).hasFieldOrPropertyWithValue("code", "DUEL_HOST_ONLY");

        random.script(0, 1000, 8, 7, 6, 5, 4, 3, 2, 1); // 남은 3종 중 첫 번째 = 반응속도
        room.rematch(b, now);
        assertThat(round()).containsEntry("kind", "REMATCH").containsEntry("game", "REACTION").containsEntry("playerCount", 2);
        readyAll(a, b);
        play(a, 3200);
        play(b, 3200);
        assertThat(phase()).isEqualTo("TIE");

        random.script(0, 1000, 8, 7, 6, 5, 4, 3, 2, 1); // 남은 2종 중 첫 번째 = 타이밍
        room.rematch(a, now);
        assertThat(round()).containsEntry("game", "TIMING");
        readyAll(a, b);
        play(a, 510);
        play(b, 490);
        assertThat(result()).containsEntry("type", "UNDECIDED").containsEntry("menu", null);
    }

    @Test
    void allNoRecordRetriesSameGameOnceThenUndecided() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "피자", null, now);
        script(REACTION);
        room.start(a, true, now);
        readyAll(a, b);
        play(a, 1500); // 신호(3초) 전 → 실격
        giveUp(b);
        assertThat(phase()).isEqualTo("REVEAL");
        assertThat(round()).containsEntry("kind", "RETRY").containsEntry("game", "REACTION");
        readyAll(a, b);
        giveUp(a);
        giveUp(b);
        assertThat(result()).containsEntry("type", "UNDECIDED");
    }

    @Test
    void singleValidRecordWinsAndDisconnectedPlayerTimesOut() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "피자", null, now);
        script(TIMING);
        room.start(a, true, now);
        tick(30_000); // 준비 시간이 지나면 자동으로 3·2·1
        assertThat(phase()).isEqualTo("PLAYING");
        tick(3000);
        play(a, 700);
        assertThat(phase()).isEqualTo("PLAYING"); // b는 연결 끊김
        tick(25_000);
        assertThat(result()).containsEntry("type", "WIN").containsEntry("menu", "떡볶이");
    }

    @Test
    void againReturnsToLobbyWithCheersCleared() {
        room.cheer(a, null, "떡볶이", null, now);
        room.cheer(b, null, "떡볶이", null, now);
        room.start(a, true, now);
        room.again(b, now);
        assertThat(phase()).isEqualTo("LOBBY");
        assertThat((List<?>) view(a).get("candidates")).isEmpty();
        room.cheer(a, null, "피자", null, now);
        room.cheer(b, null, "치킨", null, now);
        script(NUMBERS);
        room.start(a, true, now);
        assertThat(round()).containsEntry("game", "NUMBERS");
    }

    @Test
    void firstAdderPicksThePhotoAndSameNameKeepsIt() {
        room.cheer(a, null, "떡볶이", new com.todaymeokkit.duel.photo.DuelPhotos.Photo("photo-1", "blog.example"), now);
        room.cheer(b, null, "떡볶이", new com.todaymeokkit.duel.photo.DuelPhotos.Photo("photo-2", "other.example"), now);
        room.cheer(c, null, "피자", null, now);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cs = (List<Map<String, Object>>) view(a).get("candidates");
        assertThat(cs.get(0)).containsEntry("photo", "photo-1").containsEntry("source", "blog.example").containsEntry("cheers", 2);
        assertThat(cs.get(1)).containsEntry("photo", null);
        assertThat(room.photoIds()).containsExactly("photo-1");
    }

    @Test
    void photoSearchIsLimitedPerRoom() {
        for (int i = 0; i < DuelRoom.PHOTO_SEARCH_PER_MINUTE; i++) assertThat(room.photoQuota(now)).isTrue();
        assertThat(room.photoQuota(now)).isFalse();
        tick(60_000);
        assertThat(room.photoQuota(now)).isTrue();
    }

    @Test
    void nicknamesAreValidatedAndHostPassesOnLeave() {
        assertThatThrownBy(() -> room.join("민지", "tok-x", now)).hasFieldOrPropertyWithValue("code", "INVALID_INPUT");
        assertThatThrownBy(() -> room.join("x", "tok-x", now)).hasFieldOrPropertyWithValue("code", "INVALID_INPUT");
        room.leave(a, now);
        assertThat(view(b).get("hostName")).isEqualTo("준호");
        assertThat(room.byToken("tok-b", now)).contains(b);
        assertThat(room.byToken("tok-a", now)).isEmpty();
    }
}
