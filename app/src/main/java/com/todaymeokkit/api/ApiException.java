package com.todaymeokkit.api;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Service에서 던지는 업무 오류. code는 클라이언트 메시지 키로 쓴다 (예: BALLOT_LOCKED). */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, String> fields;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public ApiException(HttpStatus status, String code, String message, Map<String, String> fields) {
        super(message);
        this.status = status;
        this.code = code;
        this.fields = fields;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
    public Map<String, String> fields() { return fields; }
}
