package com.snippet.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

/**
 * 컨트롤러 공통 — {@code Map} 요청 본문의 값 꺼내기와 연·월 파라미터 기본값.
 *
 * <p>본문 값은 형 변환만 하고 검증하지 않는다 (숫자 칸에 문자열이 오면 예전처럼 ClassCastException).
 */
final class RequestValues {

    private RequestValues() {
    }

    /** 숫자 값 (없거나 null이면 null). */
    static Integer integer(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value != null ? ((Number) value).intValue() : null;
    }

    /** ISO 날짜 문자열 "yyyy-MM-dd" (없거나 null이면 null). */
    static LocalDate date(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value != null ? LocalDate.parse((String) value) : null;
    }

    /** 연도를 안 보내면 올해. */
    static int yearOrCurrent(Integer year) {
        return year != null ? year : LocalDate.now().getYear();
    }

    /** 연·월 중 하나라도 안 보내면 이번 달. */
    static YearMonth monthOrCurrent(Integer year, Integer month) {
        return (year != null && month != null) ? YearMonth.of(year, month) : YearMonth.now();
    }
}
