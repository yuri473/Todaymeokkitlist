package com.todaymeokkit.duel;

import com.todaymeokkit.duel.photo.DuelPhotos;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.domain.MenuKeys;
import com.todaymeokkit.domain.TextRules;
import com.todaymeokkit.duel.DuelRules.Entry;
import com.todaymeokkit.duel.DuelRules.Judgement;
import com.todaymeokkit.duel.DuelRules.Params;
import com.todaymeokkit.duel.DuelRules.Tap;
import com.todaymeokkit.service.GameRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;

/**
 * 메뉴 배틀 방 하나 (서버 메모리, docs/CONTRACT.md §9, design/b-screens/README.md D1~D7).
 * 모든 공개 메서드는 이 객체로 동기화되어 응원·시작·제출·마감이 한 줄로 처리된다.
 * 시간에 따른 전환(카운트다운·마감)은 요청이 올 때 advance(now)로 처리한다.
 *
 * 흐름: LOBBY(후보·응원) → REVEAL(종목 공개, 준비) → PLAYING(3·2·1 후 각자 1회) →
 *       RESULT(승리·같은 메뉴·미결정) 또는 TIE(공동 1등 재대결 대기) → … → 한 판 더(LOBBY).
 */
public final class DuelRoom {
    public static final int MAX_PLAYERS = 12;
    public static final int MAX_CANDIDATES = 30;
    public static final int MIN_READY = 2;
    public static final int MAX_REMATCHES = 2;
    static final int PHOTO_SEARCH_PER_MINUTE = 20;
    static final Duration REVEAL_TIMEOUT = Duration.ofSeconds(30);
    static final Duration COUNTDOWN = Duration.ofSeconds(3);
    /** 카운트다운이 끝난 뒤 이 시간 안에 시작하지 않으면 그 판은 무기록. */
    static final Duration BEGIN_WINDOW = Duration.ofSeconds(10);
    /** 네트워크 지연을 감안해 종목 제한 시간 뒤에 더 기다리는 시간. */
    static final Duration SUBMIT_GRACE = Duration.ofSeconds(5);
    /** 클라이언트가 잰 시간은 서버가 본 시간(시작 요청 도착 → 제출 도착)보다 이만큼까지만 길 수 있다. */
    static final long CLOCK_TOLERANCE_MS = 1_000;
    static final Duration ONLINE_WINDOW = Duration.ofSeconds(10);

    public enum Phase { LOBBY, REVEAL, PLAYING, TIE, RESULT }
    public enum RoundKind { MAIN, RETRY, REMATCH }
    public enum ResultType { WIN, SAME_MENU, UNDECIDED }

    static final class Player {
        final String id;
        final String token;
        final String nickname;
        final Instant joinedAt;
        String cheer;
        Instant lastSeen;

        Player(String id, String token, String nickname, Instant now) {
            this.id = id;
            this.token = token;
            this.nickname = nickname;
            this.joinedAt = now;
            this.lastSeen = now;
        }
    }

    /** photo: 사진 검색에서 고른 번호(없으면 null), source: 사진 출처 사이트. */
    record Candidate(String id, String key, String name, String photo, String source) {}

    static final class Attempt {
        Instant begunAt;
        boolean submitted;
        Long score;
        boolean rejected;
    }

    static final class Round {
        final RoundKind kind;
        final int number;
        final DuelGame game;
        final Params params;
        final List<String> players;
        final Set<String> ready = new HashSet<>();
        final Map<String, Attempt> attempts = new HashMap<>();
        final Instant revealedAt;
        Instant startsAt;

        Round(RoundKind kind, int number, DuelGame game, Params params, List<String> players, Instant now) {
            this.kind = kind;
            this.number = number;
            this.game = game;
            this.params = params;
            this.players = List.copyOf(players);
            this.revealedAt = now;
            for (String p : players) attempts.put(p, new Attempt());
        }

        Instant deadline() {
            return startsAt.plusMillis(game.limitMs()).plus(BEGIN_WINDOW).plus(SUBMIT_GRACE);
        }
    }

    private final String code;
    private final GameRandom random;
    private final Map<String, Player> players = new LinkedHashMap<>();
    private final Map<String, Candidate> candidates = new LinkedHashMap<>();
    private String hostId;
    private Phase phase = Phase.LOBBY;
    private long version = 1;
    private Instant lastActivity;
    private int nextId = 1;

    // 한 경기(시작 ~ 결과) 동안 고정되는 값
    private Map<String, String> snapshot = Map.of();      // 참가자 → 응원 후보 (시작 시 고정)
    private final Set<DuelGame> usedGames = EnumSet.noneOf(DuelGame.class);
    private int rematches;
    private boolean retried;
    private int roundNumber;
    private Round round;
    private Round lastPlayed;
    private ResultType result;
    private String winner;

    DuelRoom(String code, GameRandom random, Instant now) {
        this.code = code;
        this.random = random;
        this.lastActivity = now;
    }

    public String code() { return code; }

    synchronized Instant lastActivity() { return lastActivity; }

    synchronized boolean isEmpty() { return players.isEmpty(); }

    // ---------------------------------------------------------------- 참가

    /** 토큰으로 참가자를 찾는다(상수 시간 비교). */
    synchronized Optional<Player> byToken(String token, Instant now) {
        if (token == null) return Optional.empty();
        byte[] given = token.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for (Player p : players.values()) {
            if (java.security.MessageDigest.isEqual(given, p.token.getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
                p.lastSeen = now;
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    synchronized Player join(String rawNickname, String token, Instant now) {
        advance(now);
        if (phase != Phase.LOBBY) throw error(HttpStatus.CONFLICT, "DUEL_STARTED", "이미 시작한 배틀이라 들어갈 수 없어요.");
        if (players.size() >= MAX_PLAYERS) throw error(HttpStatus.CONFLICT, "DUEL_FULL", "배틀 인원이 가득 찼어요.");
        String nickname = TextRules.clean(rawNickname, TextRules.NICKNAME_MIN, TextRules.NICKNAME_MAX);
        if (nickname == null) throw invalid("nickname", "닉네임은 2–20자로 입력해 주세요.");
        if (players.values().stream().anyMatch(p -> p.nickname.equals(nickname))) {
            throw invalid("nickname", "이미 같은 닉네임이 있어요.");
        }
        Player p = new Player("p" + nextId++, token, nickname, now);
        players.put(p.id, p);
        if (hostId == null) hostId = p.id;
        touch(now);
        return p;
    }

    /** 대기실에서만 나갈 수 있다. 응원도 함께 빠지고, 방장이면 다음 참가자에게 넘긴다. */
    synchronized void leave(Player p, Instant now) {
        advance(now);
        if (phase != Phase.LOBBY) throw error(HttpStatus.CONFLICT, "DUEL_STARTED", "경기 중에는 나갈 수 없어요.");
        players.remove(p.id);
        if (p.id.equals(hostId)) hostId = players.isEmpty() ? null : players.keySet().iterator().next();
        touch(now);
    }

    // ---------------------------------------------------------------- 대기실

    /** 기존 후보를 누르거나(candidateId) 새 이름을 입력해(name) 응원한다. 같은 이름은 같은 후보다. */
    synchronized void cheer(Player p, String candidateId, String rawName, DuelPhotos.Photo photo, Instant now) {
        advance(now);
        requireLobby();
        Candidate target;
        if (candidateId != null) {
            target = candidates.get(candidateId);
            if (target == null || cheers(target.id()) == 0) throw error(HttpStatus.NOT_FOUND, "CANDIDATE_GONE", "이 메뉴 후보는 이제 없어요.");
        } else {
            String name = TextRules.clean(rawName, 1, 40);
            if (name == null) throw invalid("name", "메뉴 이름은 1–40자로 입력해 주세요.");
            String key = MenuKeys.normalize(name).replace(" ", "");
            target = candidates.values().stream().filter(c -> c.key().equals(key)).findFirst().orElse(null);
            if (target == null) {
                if (candidates.size() >= MAX_CANDIDATES) throw error(HttpStatus.CONFLICT, "CANDIDATE_LIMIT", "메뉴 후보를 더 추가할 수 없어요.");
                target = new Candidate("c" + nextId++, key, name, photo == null ? null : photo.id(), photo == null ? null : photo.source());
                candidates.put(target.id(), target);
            }
        }
        if (!target.id().equals(p.cheer)) {
            p.cheer = target.id();
            touch(now);
        }
    }

    synchronized void start(Player p, boolean confirmEarly, Instant now) {
        advance(now);
        requireLobby();
        requireHost(p);
        List<Player> ready = players.values().stream().filter(x -> x.cheer != null).toList();
        if (ready.size() < MIN_READY) {
            throw error(HttpStatus.CONFLICT, "DUEL_NOT_ENOUGH", "2명 이상 응원하면 시작할 수 있어요.");
        }
        int waiting = players.size() - ready.size();
        if (waiting > 0 && !confirmEarly) {
            throw new ApiException(HttpStatus.CONFLICT, "DUEL_CONFIRM_EARLY", "아직 응원을 고르지 않은 사람이 있어요.",
                    Map.of("waiting", String.valueOf(waiting)));
        }
        Map<String, String> snap = new LinkedHashMap<>();
        for (Player x : ready) snap.put(x.id, x.cheer);
        snapshot = Collections.unmodifiableMap(snap);
        usedGames.clear();
        rematches = 0;
        retried = false;
        roundNumber = 0;
        lastPlayed = null;
        if (new HashSet<>(snap.values()).size() == 1) { // 모두 같은 메뉴: 게임 생략
            finish(ResultType.SAME_MENU, snap.values().iterator().next());
        } else {
            reveal(RoundKind.MAIN, pickGame(), List.copyOf(snap.keySet()), now);
        }
        touch(now);
    }

    // ---------------------------------------------------------------- 경기

    /** 종목 공개 화면의 '준비됐어요'. 이번 판 참가자 전원이 준비하면 3·2·1을 시작한다. */
    synchronized void ready(Player p, Instant now) {
        advance(now);
        if (phase != Phase.REVEAL) throw error(HttpStatus.CONFLICT, "DUEL_NOT_REVEAL", "지금은 준비할 수 없어요.");
        requireInRound(p);
        if (round.ready.add(p.id) && round.ready.size() == round.players.size()) startCountdown(now);
        touch(now);
    }

    /** 카운트다운이 끝나 내 기기에서 측정을 시작했다. 한 판에 한 번뿐이고, 새로고침해도 다시 할 수 없다. */
    synchronized Params begin(Player p, Instant now) {
        advance(now);
        if (phase != Phase.PLAYING || now.isBefore(round.startsAt.minusMillis(500))) {
            throw error(HttpStatus.CONFLICT, "DUEL_NOT_PLAYING", "아직 시작하지 않았어요.");
        }
        requireInRound(p);
        Attempt a = round.attempts.get(p.id);
        if (a.begunAt != null) throw error(HttpStatus.CONFLICT, "DUEL_ATTEMPT_USED", "이번 판의 기회를 이미 썼어요.");
        if (now.isAfter(round.startsAt.plus(BEGIN_WINDOW))) {
            throw error(HttpStatus.CONFLICT, "DUEL_TOO_LATE", "시작 시간이 지나 이번 판은 기록 없이 끝나요.");
        }
        a.begunAt = now;
        touch(now);
        return round.params;
    }

    /** 입력 시각을 받아 서버가 채점한다. 같은 판에 다시 보내면 처음 결과를 그대로 둔다. */
    synchronized void submit(Player p, List<Tap> taps, Instant now) {
        advance(now);
        if (phase != Phase.PLAYING) throw error(HttpStatus.CONFLICT, "DUEL_NOT_PLAYING", "기록을 받을 수 있는 때가 아니에요.");
        requireInRound(p);
        Attempt a = round.attempts.get(p.id);
        if (a.submitted) return;
        if (a.begunAt == null) throw error(HttpStatus.CONFLICT, "DUEL_NOT_BEGUN", "시작하지 않은 기록은 받을 수 없어요.");
        a.submitted = true;
        long serverElapsed = Duration.between(a.begunAt, now).toMillis();
        double claimed = taps == null || taps.isEmpty() ? 0 : taps.get(taps.size() - 1).t();
        if (claimed > serverElapsed + CLOCK_TOLERANCE_MS) {
            a.rejected = true; // 실제로 흐른 시간보다 긴 기록: 받지 않는다
        } else {
            OptionalLong s = DuelRules.score(round.game, round.params, taps);
            a.score = s.isPresent() ? s.getAsLong() : null;
        }
        touch(now);
        if (round.attempts.values().stream().allMatch(x -> x.submitted)) judge(now);
    }

    /** 공동 1등(서로 다른 메뉴)의 재대결 시작. 공동 1등 본인이나 방장이 누른다. */
    synchronized void rematch(Player p, Instant now) {
        advance(now);
        if (phase != Phase.TIE) throw error(HttpStatus.CONFLICT, "DUEL_NOT_TIE", "재대결할 수 없는 상태예요.");
        if (!lastPlayed.players.contains(p.id) || !tiedOf(lastPlayed).contains(p.id)) requireHost(p);
        rematches++;
        retried = false;
        reveal(RoundKind.REMATCH, pickGame(), tiedOf(lastPlayed), now);
        touch(now);
    }

    /** 한 판 더: 같은 방에서 응원부터 다시. 종목은 4종 전체에서 다시 고른다. */
    synchronized void again(Player p, Instant now) {
        advance(now);
        if (phase != Phase.RESULT) throw error(HttpStatus.CONFLICT, "DUEL_NOT_FINISHED", "결과가 나온 뒤에 다시 할 수 있어요.");
        for (Player x : players.values()) x.cheer = null;
        snapshot = Map.of();
        round = null;
        lastPlayed = null;
        result = null;
        winner = null;
        phase = Phase.LOBBY;
        touch(now);
    }

    // ---------------------------------------------------------------- 시간 전환·판정

    /** 시간이 지나 생기는 전환: 준비 시간 초과 → 카운트다운, 마감 → 판정. */
    synchronized void advance(Instant now) {
        if (phase == Phase.REVEAL && !now.isBefore(round.revealedAt.plus(REVEAL_TIMEOUT))) startCountdown(now);
        if (phase == Phase.PLAYING && !now.isBefore(round.deadline())) judge(now);
    }

    private void startCountdown(Instant now) {
        round.startsAt = now.plus(COUNTDOWN);
        phase = Phase.PLAYING;
        version++;
    }

    private void judge(Instant now) {
        List<Entry> entries = new ArrayList<>();
        for (String id : round.players) entries.add(new Entry(id, snapshot.get(id), round.attempts.get(id).score));
        Judgement j = DuelRules.judge(entries);
        lastPlayed = round;
        round = null;
        switch (j.outcome()) {
            case WIN -> finish(ResultType.WIN, j.candidateId());
            case TIE -> {
                if (rematches < MAX_REMATCHES) {
                    phase = Phase.TIE;
                } else {
                    finish(ResultType.UNDECIDED, null);
                }
            }
            case NO_RECORD -> {
                if (!retried) {
                    retried = true;
                    reveal(RoundKind.RETRY, lastPlayed.game, lastPlayed.players, now);
                } else {
                    finish(ResultType.UNDECIDED, null);
                }
            }
        }
        version++;
        lastActivity = now;
    }

    private void reveal(RoundKind kind, DuelGame game, List<String> roundPlayers, Instant now) {
        usedGames.add(game);
        int signal = DuelRules.SIGNAL_MIN_MS + random.nextInt(DuelRules.SIGNAL_MAX_MS - DuelRules.SIGNAL_MIN_MS + 1);
        List<Integer> layout = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9));
        for (int i = layout.size() - 1; i > 0; i--) Collections.swap(layout, i, random.nextInt(i + 1)); // Fisher–Yates
        round = new Round(kind, ++roundNumber, game, new Params(signal, List.copyOf(layout)), roundPlayers, now);
        phase = Phase.REVEAL;
        version++;
    }

    /** 이번 경기에서 아직 하지 않은 종목 중 균등 랜덤(첫 판은 4종 전체). */
    private DuelGame pickGame() {
        List<DuelGame> left = Arrays.stream(DuelGame.values()).filter(g -> !usedGames.contains(g)).toList();
        return left.get(random.nextInt(left.size()));
    }

    private void finish(ResultType type, String winnerId) {
        result = type;
        winner = winnerId;
        phase = Phase.RESULT;
        version++;
    }

    private List<String> tiedOf(Round r) {
        Long best = r.attempts.values().stream().map(a -> a.score).filter(Objects::nonNull).min(Long::compare).orElse(null);
        return r.players.stream().filter(id -> best != null && best.equals(r.attempts.get(id).score)).toList();
    }

    private int cheers(String candidateId) {
        return (int) players.values().stream().filter(p -> candidateId.equals(p.cheer)).count();
    }

    // ---------------------------------------------------------------- 화면 상태

    /** 참가자(또는 아직 들어오지 않은 방문자, me=null)에게 보이는 상태. 응원 0명 후보는 숨긴다. */
    synchronized Map<String, Object> view(Player me, Instant now) {
        advance(now);
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("code", code);
        v.put("version", version);
        v.put("phase", phase.name());
        v.put("hostName", hostId == null ? null : players.get(hostId).nickname);
        v.put("me", me == null ? null : Map.of("id", me.id, "nickname", me.nickname, "host", me.id.equals(hostId),
                "cheer", me.cheer == null ? "" : me.cheer, "inMatch", snapshot.containsKey(me.id)));
        List<Map<String, Object>> ps = new ArrayList<>();
        for (Player p : players.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.id);
            m.put("nickname", p.nickname);
            m.put("host", p.id.equals(hostId));
            m.put("ready", phase == Phase.LOBBY ? p.cheer != null : snapshot.containsKey(p.id));
            m.put("online", !now.isAfter(p.lastSeen.plus(ONLINE_WINDOW)));
            ps.add(m);
        }
        v.put("players", ps);
        List<Map<String, Object>> cs = new ArrayList<>();
        Map<String, String> cheerOf = new LinkedHashMap<>();
        if (phase == Phase.LOBBY) players.values().forEach(p -> { if (p.cheer != null) cheerOf.put(p.id, p.cheer); });
        else cheerOf.putAll(snapshot);
        for (Candidate c : candidates.values()) {
            List<String> who = cheerOf.entrySet().stream().filter(e -> e.getValue().equals(c.id()))
                    .map(e -> players.containsKey(e.getKey()) ? players.get(e.getKey()).nickname : "?").toList();
            if (who.isEmpty()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id());
            m.put("name", c.name());
            m.put("photo", c.photo());
            m.put("source", c.source());
            m.put("cheers", who.size());
            m.put("cheerers", who);
            cs.add(m);
        }
        v.put("candidates", cs);
        v.put("round", round == null ? null : roundView(round, me, now));
        v.put("played", lastPlayed == null ? null : rankingView(lastPlayed));
        v.put("tied", phase == Phase.TIE ? tiedOf(lastPlayed).stream().map(this::playerBrief).toList() : List.of());
        v.put("rematch", Map.of("done", rematches, "max", MAX_REMATCHES));
        v.put("result", result == null ? null : resultView());
        return v;
    }

    private Map<String, Object> roundView(Round r, Player me, Instant now) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", r.kind.name());
        m.put("number", r.number);
        m.put("game", r.game.name());
        m.put("limitMs", r.game.limitMs());
        m.put("readyCount", r.ready.size());
        m.put("playerCount", r.players.size());
        m.put("startsInMs", r.startsAt == null ? null : Duration.between(now, r.startsAt).toMillis());
        m.put("endsInMs", r.startsAt == null ? null : Duration.between(now, r.deadline()).toMillis());
        List<Map<String, Object>> status = new ArrayList<>();
        for (String id : r.players) {
            Attempt a = r.attempts.get(id);
            Player p = players.get(id);
            String s = a.submitted ? "SUBMITTED" : a.begunAt != null ? "PLAYING" : r.ready.contains(id) ? "READY" : "WAITING";
            status.add(Map.of("id", id, "nickname", p == null ? "?" : p.nickname, "state", s,
                    "online", p != null && !now.isAfter(p.lastSeen.plus(ONLINE_WINDOW))));
        }
        m.put("players", status);
        if (me != null && r.attempts.containsKey(me.id)) {
            Attempt a = r.attempts.get(me.id);
            Map<String, Object> mine = new LinkedHashMap<>();
            mine.put("ready", r.ready.contains(me.id));
            mine.put("begun", a.begunAt != null);
            mine.put("submitted", a.submitted);
            mine.put("score", a.score);
            mine.put("rejected", a.rejected);
            m.put("mine", mine);
        }
        return m;
    }

    private Map<String, Object> rankingView(Round r) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String id : r.players) {
            Attempt a = r.attempts.get(id);
            Map<String, Object> row = new LinkedHashMap<>(playerBrief(id));
            row.put("score", a.score);
            row.put("rejected", a.rejected);
            rows.add(row);
        }
        rows.sort(Comparator.comparing((Map<String, Object> x) -> x.get("score") == null)
                .thenComparing(x -> x.get("score") == null ? 0L : (Long) x.get("score"))
                .thenComparing(x -> (String) x.get("nickname")));
        return Map.of("game", r.game.name(), "unit", r.game.unit().name(), "kind", r.kind.name(), "rows", rows);
    }

    private Map<String, Object> playerBrief(String id) {
        Player p = players.get(id);
        Candidate c = candidates.get(snapshot.get(id));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("nickname", p == null ? "?" : p.nickname);
        m.put("menu", c == null ? "" : c.name());
        return m;
    }

    private Map<String, Object> resultView() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", result.name());
        Candidate c = winner == null ? null : candidates.get(winner);
        m.put("menu", c == null ? null : c.name());
        m.put("photo", c == null ? null : c.photo());
        return m;
    }

    private final java.util.ArrayDeque<Instant> photoSearches = new java.util.ArrayDeque<>();

    /** 사진 검색 횟수 제한: 방마다 1분에 PHOTO_SEARCH_PER_MINUTE번. */
    synchronized boolean photoQuota(Instant now) {
        while (!photoSearches.isEmpty() && !photoSearches.peekFirst().isAfter(now.minus(Duration.ofMinutes(1)))) photoSearches.pollFirst();
        if (photoSearches.size() >= PHOTO_SEARCH_PER_MINUTE) return false;
        photoSearches.addLast(now);
        return true;
    }

    /** 지금 후보에 쓰이는 사진 번호(사진 유효 기간 연장용). */
    synchronized List<String> photoIds() {
        return candidates.values().stream().map(Candidate::photo).filter(Objects::nonNull).toList();
    }

    // ---------------------------------------------------------------- 도우미

    private void touch(Instant now) {
        version++;
        lastActivity = now;
    }

    private void requireLobby() {
        if (phase != Phase.LOBBY) throw error(HttpStatus.CONFLICT, "DUEL_STARTED", "시작한 뒤에는 응원을 바꿀 수 없어요.");
    }

    private void requireHost(Player p) {
        if (!p.id.equals(hostId)) throw error(HttpStatus.FORBIDDEN, "DUEL_HOST_ONLY", "방장만 할 수 있어요.");
    }

    private void requireInRound(Player p) {
        if (round == null || !round.players.contains(p.id)) {
            throw error(HttpStatus.FORBIDDEN, "DUEL_NOT_IN_ROUND", "이번 판 참가자가 아니에요.");
        }
    }

    static ApiException error(HttpStatus status, String code, String message) {
        return new ApiException(status, code, message);
    }

    static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", message, Map.of(field, message));
    }
}
