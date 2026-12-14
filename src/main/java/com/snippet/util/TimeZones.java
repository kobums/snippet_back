package com.snippet.util;

import java.time.ZoneId;

/** 날짜 집계 기준 시간대. 서비스 사용자가 한국에 있어 하루의 경계를 KST로 자른다. */
public final class TimeZones {

    /** 어노테이션(@Scheduled zone 등)에 쓰는 문자열 */
    public static final String KST_ID = "Asia/Seoul";
    public static final ZoneId KST = ZoneId.of(KST_ID);

    private TimeZones() {
    }
}
