package com.moadok.server.auth;

import com.moadok.server.auth.AuthDtos.AuthResponse;
import com.moadok.server.auth.AuthDtos.LoginRequest;
import com.moadok.server.auth.AuthDtos.SignUpRequest;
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

class AuthServiceTest {
    private UserRepository users;
    private RefreshSessionRepository sessions;
    private PasswordEncoder passwords;
    private JwtService jwt;
    private GoogleIdentityVerifier googleVerifier;
    private ProfileService profiles;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        sessions = mock(RefreshSessionRepository.class);
        passwords = mock(PasswordEncoder.class);
        jwt = mock(JwtService.class);
        googleVerifier = mock(GoogleIdentityVerifier.class);
        profiles = mock(ProfileService.class);
        service = new AuthService(users, sessions, passwords, jwt, googleVerifier, profiles);
    }

    @Test
    void signupCreatesUserAndInitializesProfile() {
        when(users.existsByEmail("test@example.com")).thenReturn(false);
        when(passwords.encode("Abcd1234!")).thenReturn("bcrypt-hash");
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 17L);
            return user;
        });
        when(jwt.issue(any(UserAccount.class))).thenReturn("signed-access-token");

        AuthResponse response = service.signup(new SignUpRequest(
                " TEST@Example.com ", "Abcd1234!", "Abcd1234!", "테스트"));

        assertEquals(17L, response.userId());
        assertEquals("test@example.com", response.email());
        assertTrue(response.newUser());
        assertEquals("Bearer", response.tokenType());
        assertEquals(900, response.expiresIn());
        assertEquals("signed-access-token", response.accessToken());
        assertNotNull(response.refreshToken());
        assertFalse(response.refreshToken().isBlank());
        verify(profiles).initialize(17L, "테스트");
        verify(sessions).save(any(RefreshSession.class));
    }

    @Test
    void signupRejectsDuplicateEmail() {
        when(users.existsByEmail("test@example.com")).thenReturn(true);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.signup(new SignUpRequest(
                        "test@example.com", "Abcd1234!", "Abcd1234!", "테스트")));
        assertEquals(ErrorCode.DUPLICATE_EMAIL, ex.getErrorCode());
        verify(users, never()).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void signupRejectsPasswordConfirmationMismatch() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.signup(new SignUpRequest(
                        "test@example.com", "Abcd1234!", "Abcd12345!", "테스트")));
        assertEquals(ErrorCode.INVALID_INPUT, ex.getErrorCode());
    }

    @Test
    void loginReturnsTokensForCorrectPassword() {
        UserAccount user = new UserAccount("test@example.com", "bcrypt-hash");
        ReflectionTestUtils.setField(user, "id", 17L);
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwords.matches("Abcd1234!", "bcrypt-hash")).thenReturn(true);
        when(jwt.issue(user)).thenReturn("signed-access-token");

        AuthResponse response = service.login(new LoginRequest(" TEST@EXAMPLE.COM ", "Abcd1234!"));
        assertFalse(response.newUser());
        assertEquals("signed-access-token", response.accessToken());
        assertNotNull(response.refreshToken());
        verify(sessions).save(any(RefreshSession.class));
    }

    @Test
    void loginRejectsIncorrectPassword() {
        UserAccount user = new UserAccount("test@example.com", "bcrypt-hash");
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwords.matches("wrong", "bcrypt-hash")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.login(new LoginRequest("test@example.com", "wrong")));
        assertEquals(ErrorCode.LOGIN_FAILED, ex.getErrorCode());
    }
}
