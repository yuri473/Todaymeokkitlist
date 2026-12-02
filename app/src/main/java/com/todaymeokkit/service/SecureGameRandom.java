package com.todaymeokkit.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class SecureGameRandom implements GameRandom {
    private final SecureRandom random = new SecureRandom();

    @Override
    public int nextInt(int bound) {
        return random.nextInt(bound);
    }
}
