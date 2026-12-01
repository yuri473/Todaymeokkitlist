package com.todaymeokkit.api;

import java.util.Map;

/** {"error":{"code","message","fields","requestId"}} 형식 (명세 §8). */
public record ApiError(Body error) {
    public record Body(String code, String message, Map<String, String> fields, String requestId) {}

    public static ApiError of(String code, String message, Map<String, String> fields, String requestId) {
        return new ApiError(new Body(code, message, fields, requestId));
    }
}
