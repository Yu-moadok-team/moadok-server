package com.moadok.server.auth;

import com.moadok.server.auth.AuthDtos.AuthResponse;
import com.moadok.server.auth.AuthDtos.GoogleLoginRequest;
import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.profile.ProfileService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GoogleAuthServiceTest {
    private UserRepository users;
    private RefreshSessionRepository sessions;
    private JwtService jwt;
    private GoogleIdentityVerifier googleVerifier;
    private ProfileService profiles;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        sessions = mock(RefreshSessionRepository.class);
        jwt = mock(JwtService.class);
        googleVerifier = mock(GoogleIdentityVerifier.class);
        profiles = mock(ProfileService.class);
        service = new AuthService(users, sessions, mock(PasswordEncoder.class),
                jwt, googleVerifier, profiles);
    }

    @Test
    void firstGoogleLoginCreatesAccountAndProfile() {
        when(googleVerifier.verify("valid-id-token"))
                .thenReturn(new GoogleIdentityVerifier.GoogleIdentity("sub-123", "NEW@GMAIL.COM", "테스트"));
        when(users.findByGoogleSubject("sub-123")).thenReturn(Optional.empty());
        when(users.existsByEmail("new@gmail.com")).thenReturn(false);
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 21L);
            return user;
        });
        when(jwt.issue(any(UserAccount.class))).thenReturn("access-token");

        AuthResponse response = service.google(new GoogleLoginRequest("valid-id-token"));

        assertTrue(response.newUser());
        assertEquals(21L, response.userId());
        assertEquals("new@gmail.com", response.email());
        verify(profiles).initialize(21L, "테스트");
        verify(sessions).save(any(RefreshSession.class));
        verify(users).saveAndFlush(argThat(u -> "sub-123".equals(u.getGoogleSubject())
                && u.getPasswordHash() == null));
    }

    @Test
    void returningGoogleAccountLogsInWithoutCreatingUser() {
        UserAccount user = new UserAccount("person@gmail.com", null, "sub-123");
        ReflectionTestUtils.setField(user, "id", 21L);
        when(googleVerifier.verify("valid-id-token"))
                .thenReturn(new GoogleIdentityVerifier.GoogleIdentity("sub-123", "person@gmail.com", "Person"));
        when(users.findByGoogleSubject("sub-123")).thenReturn(Optional.of(user));
        when(jwt.issue(user)).thenReturn("access-token");

        AuthResponse response = service.google(new GoogleLoginRequest("valid-id-token"));

        assertFalse(response.newUser());
        assertEquals(21L, response.userId());
        verify(users, never()).saveAndFlush(any(UserAccount.class));
        verifyNoInteractions(profiles);
        verify(sessions).save(any(RefreshSession.class));
    }

    @Test
    void doesNotAutomaticallyLinkExistingPasswordAccount() {
        when(googleVerifier.verify("valid-id-token"))
                .thenReturn(new GoogleIdentityVerifier.GoogleIdentity("sub-123", "person@example.com", "Person"));
        when(users.findByGoogleSubject("sub-123")).thenReturn(Optional.empty());
        when(users.existsByEmail("person@example.com")).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.google(new GoogleLoginRequest("valid-id-token")));
        assertEquals(ErrorCode.LOGIN_FAILED, error.getErrorCode());
        verify(users, never()).saveAndFlush(any(UserAccount.class));
        verifyNoInteractions(profiles);
    }

    @Test
    void invalidGoogleIdTokenDoesNotCreateAccount() {
        when(googleVerifier.verify("invalid"))
                .thenThrow(new BusinessException(ErrorCode.LOGIN_FAILED));

        assertThrows(BusinessException.class,
                () -> service.google(new GoogleLoginRequest("invalid")));
        verifyNoInteractions(users, profiles);
    }
}
