package com.snippet.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReservedEmailDomainTest {

    @Test
    @DisplayName("문서용 예약 도메인은 거른다")
    void reservedDomains() {
        assertThat(ReservedEmailDomain.isReserved("test@example.com")).isTrue();
        assertThat(ReservedEmailDomain.isReserved("a@EXAMPLE.org")).isTrue();
        assertThat(ReservedEmailDomain.isReserved("a@mail.example.net")).isTrue();
    }

    @Test
    @DisplayName("예약 TLD(.test, .local 등)는 거른다")
    void reservedTlds() {
        assertThat(ReservedEmailDomain.isReserved("newuser@test.local")).isTrue();
        assertThat(ReservedEmailDomain.isReserved("a@foo.test")).isTrue();
        assertThat(ReservedEmailDomain.isReserved("a@foo.invalid")).isTrue();
        assertThat(ReservedEmailDomain.isReserved("a@localhost")).isTrue();
    }

    @Test
    @DisplayName("일반 도메인은 통과시킨다")
    void normalDomains() {
        assertThat(ReservedEmailDomain.isReserved("someone@gmail.com")).isFalse();
        assertThat(ReservedEmailDomain.isReserved("someone@naver.com")).isFalse();
        assertThat(ReservedEmailDomain.isReserved("someone@myexample.com")).isFalse();
        assertThat(ReservedEmailDomain.isReserved("someone@testing.co.kr")).isFalse();
    }

    @Test
    @DisplayName("도메인이 없으면 받을 수 없는 주소로 본다")
    void malformed() {
        assertThat(ReservedEmailDomain.isReserved(null)).isTrue();
        assertThat(ReservedEmailDomain.isReserved("no-at-sign")).isTrue();
        assertThat(ReservedEmailDomain.isReserved("a@")).isTrue();
    }
}
