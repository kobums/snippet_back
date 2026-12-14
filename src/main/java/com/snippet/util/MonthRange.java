package com.snippet.util;

import java.time.LocalDateTime;
import java.time.YearMonth;

/** 한 달의 시작(1일 00:00:00)과 끝(말일 23:59:59) — 월별 조회 쿼리의 기간. */
public record MonthRange(LocalDateTime start, LocalDateTime end) {

    public static MonthRange of(int year, int month) {
        YearMonth yearMonth = YearMonth.of(year, month);
        return new MonthRange(yearMonth.atDay(1).atStartOfDay(), yearMonth.atEndOfMonth().atTime(23, 59, 59));
    }
}
