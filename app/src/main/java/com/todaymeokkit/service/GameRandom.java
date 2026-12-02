package com.todaymeokkit.service;

/** 게임 난수. 운영은 CSPRNG, 테스트는 정해진 값으로 바꿔 끼운다. */
public interface GameRandom {
    /** 0 이상 bound 미만의 균등 정수. */
    int nextInt(int bound);
}
