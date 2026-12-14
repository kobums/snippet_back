package com.snippet.util;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/** 외부 API 호출용 RestTemplate. */
public final class RestTemplates {

    /** 도서 API(YES24·국립중앙도서관) — 검색 응답이 느리면 다른 출처로 넘어가도록 짧게 끊는다. */
    private static final Duration BOOK_API_CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration BOOK_API_READ_TIMEOUT = Duration.ofSeconds(8);

    private RestTemplates() {
    }

    /** 연결 3초·응답 8초 */
    public static RestTemplate bookApi() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(BOOK_API_CONNECT_TIMEOUT);
        factory.setReadTimeout(BOOK_API_READ_TIMEOUT);
        return new RestTemplate(factory);
    }
}
