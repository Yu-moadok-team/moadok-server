package com.moadok.server.auth;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** 서버에서 검증된 JWT의 subject를 현재 회원 ID로 사용합니다. */
public final class CurrentUser {
    private CurrentUser() {}

    public static Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        try {
            long userId = Long.parseLong(auth.getName());
            if (userId > 0) {
                return userId;
            }
        } catch (NumberFormatException ignored) {
            // 검증된 숫자 ID가 아니면 거부합니다.
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
}
