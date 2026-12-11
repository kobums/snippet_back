package com.snippet.util;

import java.util.Locale;
import java.util.Set;

/**
 * 메일을 받을 수 없는 예약 도메인 판별 (RFC 2606 / RFC 6761).
 *
 * <p>example.com 같은 문서용 도메인과 .test·.local 같은 예약 TLD로 인증 코드를 보내면
 * 매번 반송(Null MX, NXDOMAIN)되어 발신 계정 평판만 깎이므로 발송 전에 거른다.
 */
public final class ReservedEmailDomain {

    private static final Set<String> RESERVED_DOMAINS = Set.of(
            "example.com", "example.net", "example.org", "localhost"
    );

    private static final Set<String> RESERVED_TLDS = Set.of(
            "test", "example", "invalid", "localhost", "local"
    );

    private ReservedEmailDomain() {
    }

    /** 이메일 주소의 도메인이 예약 도메인이면 true. 형식이 이상해 도메인을 못 읽어도 true. */
    public static boolean isReserved(String email) {
        if (email == null) {
            return true;
        }
        int at = email.lastIndexOf('@');
        if (at < 0 || at == email.length() - 1) {
            return true;
        }
        String domain = email.substring(at + 1).trim().toLowerCase(Locale.ROOT);
        while (domain.endsWith(".")) {
            domain = domain.substring(0, domain.length() - 1);
        }
        if (domain.isEmpty()) {
            return true;
        }
        for (String reserved : RESERVED_DOMAINS) {
            if (domain.equals(reserved) || domain.endsWith("." + reserved)) {
                return true;
            }
        }
        int dot = domain.lastIndexOf('.');
        String tld = dot < 0 ? domain : domain.substring(dot + 1);
        return RESERVED_TLDS.contains(tld);
    }
}
