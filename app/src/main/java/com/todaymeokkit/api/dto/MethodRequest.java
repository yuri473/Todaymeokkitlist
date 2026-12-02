package com.todaymeokkit.api.dto;

import jakarta.validation.constraints.NotBlank;

/** 3차 방법: MAJORITY 또는 GAME. */
public record MethodRequest(@NotBlank(message = "방법을 골라 주세요.") String method) {}
