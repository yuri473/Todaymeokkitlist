package com.todaymeokkit.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/**
 * {"error":{"code","message","fields","requestId"}} 형식 (명세 §8).
 * CSV처럼 행 단위 오류가 있으면 rows에 [{row, message}]를 담는다.
 */
public record ApiError(Body error) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Body(String code, String message, Map<String, String> fields, String requestId, List<RowError> rows) {}

    public record RowError(int row, String message) {}

    public static ApiError of(String code, String message, Map<String, String> fields, String requestId) {
        return new ApiError(new Body(code, message, fields, requestId, null));
    }

    public static ApiError of(String code, String message, Map<String, String> fields, String requestId,
                              List<RowError> rows) {
        return new ApiError(new Body(code, message, fields, requestId, rows));
    }
}
