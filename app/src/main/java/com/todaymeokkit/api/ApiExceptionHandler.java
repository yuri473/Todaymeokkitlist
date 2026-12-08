package com.todaymeokkit.api;

import com.todaymeokkit.config.RequestIdFilter;
import com.todaymeokkit.web.ServerText;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** /api/** REST 컨트롤러 공통 오류 응답. */
@RestControllerAdvice(basePackages = "com.todaymeokkit.api")
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final ServerText text;

    public ApiExceptionHandler(ServerText text) {
        this.text = text;
    }

    private ResponseEntity<ApiError> body(HttpStatus status, String code, String message, Map<String, String> fields,
                                          List<ApiError.RowError> rows, Locale locale) {
        List<ApiError.RowError> localizedRows = rows == null ? null
                : rows.stream().map(r -> new ApiError.RowError(r.row(), text.translate(r.message(), locale))).toList();
        return ResponseEntity.status(status).body(ApiError.of(code, text.translate(message, locale),
                text.translate(fields, locale), requestId(), localizedRows));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApi(ApiException e, Locale locale) {
        return body(e.status(), e.code(), e.getMessage(), e.fields(), e.rows(), locale);
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleTooLarge(Exception e, Locale locale) {
        return body(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "CSV 파일은 64KB 이하로 올려 주세요.", Map.of(), null, locale);
    }

    @ExceptionHandler({org.springframework.web.multipart.MultipartException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    public ResponseEntity<ApiError> handleMultipart(Exception e, Locale locale) {
        return body(HttpStatus.BAD_REQUEST, "FILE_REQUIRED", "CSV 파일을 선택해 주세요.", Map.of(), null, locale);
    }

    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(Exception e, Locale locale) {
        return body(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FORMAT", "지원하지 않는 형식이에요.", Map.of(), null, locale);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e, Locale locale) {
        Map<String, String> fields = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(fe -> fields.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        return body(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "입력값을 확인해 주세요.", fields, null, locale);
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(Exception e, Locale locale) {
        return body(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "요청 형식이 올바르지 않아요.", Map.of(), null, locale);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnknown(Exception e, Locale locale) {
        log.error("unhandled error requestId={}", requestId(), e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "잠시 후 다시 시도해 주세요.", Map.of(), null, locale);
    }

    private static String requestId() {
        return MDC.get(RequestIdFilter.MDC_KEY);
    }
}
