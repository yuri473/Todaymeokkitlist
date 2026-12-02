package com.todaymeokkit.api.dto;

/** 조기 마감 확인. confirm=true 필수. */
public record CloseRequest(boolean confirm) {}
