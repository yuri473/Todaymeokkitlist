package com.todaymeokkit.service;

/** 홈 '이어서 하기'와 초대 링크 안내용 요약. */
public record RoomSummary(String code, String title, String state, int participantCount, boolean host) {}
