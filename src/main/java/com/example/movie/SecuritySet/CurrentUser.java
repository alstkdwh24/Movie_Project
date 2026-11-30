package com.example.movie.SecuritySet;

import org.springframework.security.core.Authentication;

/** 컨트롤러에서 로그인 사용자의 권한을 볼 때 쓴다. ROLE_1=일반 회원, ROLE_2=관리자 */
public final class CurrentUser {

    public static final String ADMIN = "ROLE_2";

    private CurrentUser() {
    }

    public static boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> ADMIN.equals(a.getAuthority()));
    }
}
