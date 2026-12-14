package com.snippet.exception;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgumentException(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(messageBody(e));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDeniedException(AccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(messageBody(e));
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    public ResponseEntity<Map<String, String>> handleTooManyAttemptsException(TooManyAttemptsException e) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS);
        if (e.getRetryAfterSeconds() > 0) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()));
        }
        return builder.body(messageBody(e));
    }

    /** ResponseStatusException은 /error 디스패치에서 인증이 빠져 401로 바뀔 수 있어 여기서 직접 응답한다. */
    @ExceptionHandler(BookSearchUnavailableException.class)
    public ResponseEntity<Map<String, String>> handleBookSearchUnavailableException(BookSearchUnavailableException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(messageBody(e));
    }

    /** 오류 응답 본문 {"message": ...} — 메시지가 null이어도 키는 남긴다 (Map.of는 null을 못 담는다). */
    private static Map<String, String> messageBody(Exception e) {
        Map<String, String> body = new HashMap<>();
        body.put("message", e.getMessage());
        return body;
    }
}
