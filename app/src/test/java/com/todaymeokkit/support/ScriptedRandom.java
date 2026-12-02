package com.todaymeokkit.support;

import com.todaymeokkit.service.GameRandom;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** 테스트용 난수: 정해 둔 값을 차례로 쓰고, 다 쓰면 고정 시드 난수로. */
public class ScriptedRandom implements GameRandom {
    private final Deque<Integer> script = new ArrayDeque<>();
    private Random fallback = new Random(42);

    public synchronized void script(int... values) {
        for (int v : values) script.addLast(v);
    }

    public synchronized void reset() {
        script.clear();
        fallback = new Random(42);
    }

    @Override
    public synchronized int nextInt(int bound) {
        if (!script.isEmpty()) {
            int v = script.pollFirst();
            if (v < 0 || v >= bound) throw new IllegalStateException("scripted " + v + " out of bound " + bound);
            return v;
        }
        return fallback.nextInt(bound);
    }
}
