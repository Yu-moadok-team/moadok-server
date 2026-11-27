package com.moadok.server.auth;

import com.moadok.server.auth.AuthDtos.AuthResponse;
import com.moadok.server.auth.AuthDtos.RefreshRequest;
import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.profile.ProfileService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthSessionServiceTest {
    private UserRepository users;
    private RefreshSessionRepository sessions;
    private JwtService jwt;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        sessions = mock(RefreshSessionRepository.class);
        jwt = mock(JwtService.class);
        service = new AuthService(users, sessions,
                mock(PasswordEncoder.class), jwt, mock(GoogleIdentityVerifier.class), mock(ProfileService.class));
    }

    @Test
    void refreshRotatesOldToken() {
        UserAccount user = account(17L);
        RefreshSession previous = new RefreshSession(17L, AuthService.hash("old-token"),
                Instant.now().plusSeconds(600));
        when(sessions.findByTokenHash(AuthService.hash("old-token")))
                .thenReturn(Optional.of(previous));
        when(users.findById(17L)).thenReturn(Optional.of(user));
        when(jwt.issue(user)).thenReturn("new-access");

        AuthResponse result = service.refresh(new RefreshRequest("old-token"));

        assertEquals("new-access", result.accessToken());
        assertNotEquals("old-token", result.refreshToken());
        assertFalse(previous.usable(Instant.now()));
        assertFalse(result.newUser());
        verify(sessions).save(any(RefreshSession.class));
    }

    @Test
    void revokedOrExpiredRefreshTokenIsRejected() {
        RefreshSession expired = new RefreshSession(17L, AuthService.hash("expired"),
                Instant.now().minusSeconds(5));
        when(sessions.findByTokenHash(AuthService.hash("expired")))
                .thenReturn(Optional.of(expired));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.refresh(new RefreshRequest("expired")));
        assertEquals(ErrorCode.TOKEN_EXPIRED, exception.getErrorCode());
        verify(sessions, never()).save(any(RefreshSession.class));
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        when(sessions.findByTokenHash(any())).thenReturn(Optional.empty());
        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.refresh(new RefreshRequest("unknown")));
        assertEquals(ErrorCode.UNAUTHORIZED, exception.getErrorCode());
    }

    @Test
    void logoutInvalidatesAccessVersionAndRefreshSessions() {
        UserAccount user = account(17L);
        when(users.findById(17L)).thenReturn(Optional.of(user));
        assertEquals(0, user.getTokenVersion());

        service.logout(17L);

        assertEquals(1, user.getTokenVersion());
        verify(sessions).deleteAllByUserId(17L);
    }

    private static UserAccount account(Long id) {
        UserAccount user = new UserAccount("test@example.com", "bcrypt-hash");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
