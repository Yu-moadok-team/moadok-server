package com.moadok.server.auth;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;

class CurrentUserTest {
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatedSubjectIsUsedAsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("17", null, java.util.List.of()));
        assertEquals(17L, CurrentUser.id());
    }

    @Test
    void missingAuthenticationIsRejected() {
        BusinessException exception = assertThrows(BusinessException.class, CurrentUser::id);
        assertEquals(ErrorCode.UNAUTHORIZED, exception.getErrorCode());
    }
}
