package com.todaymeokkit.api;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Service에서 던지는 업무 오류. code는 클라이언트 메시지 키로 쓴다 (예: BALLOT_LOCKED). */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fields;
    private final java.util.List<ApiError.RowError> rows;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public ApiException(HttpStatus status, String code, String message, Map<String, String> fields) {
        this(status, code, message, fields, null);
    }

    public ApiException(HttpStatus status, String code, String message, Map<String, String> fields,
                        java.util.List<ApiError.RowError> rows) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
        this.rows = rows;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
    public Map<String, String> fields() { return fields; }
    public java.util.List<ApiError.RowError> rows() { return rows; }
}
