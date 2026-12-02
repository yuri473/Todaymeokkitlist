package com.todaymeokkit.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 로그인 실패 제한: IP+아이디 기준 5분에 5회 (명세 §9). 단일 서버 메모리 기준.
 */
@Component
public class LoginAttemptLimiter {
    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(5);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public boolean isBlocked(String ip, String username) {
        Deque<Instant> q = failures.get(key(ip, username));
        if (q == null) return false;
        synchronized (q) {
            prune(q);
            return q.size() >= MAX_FAILURES;
        }
    }

    public void recordFailure(String ip, String username) {
        Deque<Instant> q = failures.computeIfAbsent(key(ip, username), k -> new ArrayDeque<>());
        synchronized (q) {
            prune(q);
            q.addLast(Instant.now(clock));
        }
    }

    public void reset(String ip, String username) {
        failures.remove(key(ip, username));
    }

    private void prune(Deque<Instant> q) {
        Instant cutoff = Instant.now(clock).minus(WINDOW);
        while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) q.pollFirst();
    }

    private static String key(String ip, String username) {
        return ip + "|" + (username == null ? "" : username.toLowerCase(java.util.Locale.ROOT));
    }
}
