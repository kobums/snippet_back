package com.snippet.exception;

import com.snippet.entity.User;

import java.util.function.Supplier;

/**
 * 서비스 공통 400 오류 — {@link GlobalExceptionHandler}가 IllegalArgumentException을 {"message": ...} 400으로 바꾼다.
 * 메시지 문구는 클라이언트에 그대로 내려가므로 바꾸지 않는다.
 */
public final class BadRequests {

    private BadRequests() {
    }

    /** "{entity} not found: {id}" */
    public static Supplier<IllegalArgumentException> notFound(String entity, Object id) {
        return () -> new IllegalArgumentException(entity + " not found: " + id);
    }

    /** 다른 사용자의 데이터면 400 "Unauthorized". */
    public static void requireOwner(User owner, Long userId) {
        if (!owner.getId().equals(userId)) {
            throw new IllegalArgumentException("Unauthorized");
        }
    }
}
