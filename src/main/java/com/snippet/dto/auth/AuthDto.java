package com.snippet.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class AuthDto {

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterRequest {
        private String email;
        private String password;
        private String name;
        private String code;
    }

    @Getter
    @AllArgsConstructor
    public static class RegisterResponse {
        private String email;
        private String message;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmailCodeRequest {
        private String email;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginRequest {
        private String email;
        private String password;
    }

    @Getter
    @AllArgsConstructor
    public static class AuthResponse {
        private Long id;
        private String email;
        private String name;
        private String token;
        private String refreshToken;
        /**
         * 관리자 여부(ADMIN_EMAILS). 화면이 관리자 메뉴를 보일지 정하는 데만 쓴다 —
         * 권한 검사는 관리자 API마다 AdminGuard가 따로 한다. 예전 웹은 관리자 API를 불러 보고
         * 403이면 일반 사용자로 봤다.
         */
        private boolean admin;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RefreshRequest {
        private String refreshToken;
    }

    @Getter
    @AllArgsConstructor
    public static class RefreshResponse {
        private String token;
        private String refreshToken;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SendCodeRequest {
        private String email;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerifyCodeRequest {
        private String email;
        private String code;
    }
}
