package com.moadok.server.auth;

import com.moadok.server.auth.AuthDtos.AuthResponse;
import com.moadok.server.auth.AuthDtos.LoginRequest;
import com.moadok.server.auth.AuthDtos.SignUpRequest;
import com.moadok.server.auth.AuthDtos.RefreshRequest;
import com.moadok.server.auth.AuthDtos.GoogleLoginRequest;
import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.profile.ProfileService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Duration REFRESH_TTL = Duration.ofDays(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RefreshSessionRepository refreshSessions;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final GoogleIdentityVerifier googleVerifier;
    private final ProfileService profiles;

    @Transactional
    public AuthResponse signup(SignUpRequest req) {
        if (!Objects.equals(req.password(), req.passwordConfirm())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "비밀번호가 일치하지 않아요");
        }
        if (req.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다");
        }
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        UserAccount user = users.saveAndFlush(new UserAccount(email, passwords.encode(req.password())));
        profiles.initialize(user.getId(), req.name().strip());
        return issueTokens(user, true);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        UserAccount user = users.findByEmail(normalize(req.email()))
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));
        if (user.getPasswordHash() == null
                || !passwords.matches(req.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        return issueTokens(user, false);
    }


    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        RefreshSession session = refreshSessions.findByTokenHash(hash(request.refreshToken()))
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (!session.usable(Instant.now())) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        }
        UserAccount user = users.findById(session.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        // 기존 Refresh Token 회전: 동일 토큰으로 재발급은 다시 허용하지 않음.
        session.revoke();
        return issueTokens(user, false);
    }

    @Transactional
    public void logout(Long userId) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        // 이후 발급 전 Access Token도 tokenVersion 불일치로 거부됨.
        user.revokeSessions();
        refreshSessions.deleteAllByUserId(userId);
    }
  
    @Transactional
    public AuthResponse google(GoogleLoginRequest request) {
        GoogleIdentityVerifier.GoogleIdentity identity = googleVerifier.verify(request.idToken());
        UserAccount user = users.findByGoogleSubject(identity.subject()).orElse(null);
        boolean newUser = false;

        if (user == null) {
            String email = normalize(identity.email());
            // 기존 비밀번호 계정은 명시적인 연동 동의 없이 자동 연결하지 않는다.
            if (users.existsByEmail(email)) {
                throw new BusinessException(ErrorCode.LOGIN_FAILED,
                        "이미 가입된 이메일입니다. 이메일 로그인 후 계정 연결이 필요합니다");
            }
            user = users.saveAndFlush(new UserAccount(email, null, identity.subject()));
            newUser = true;
            String name = identity.name();
            if (name == null || name.isBlank()) {
                name = "사용자";
            } else {
                name = name.strip();
                if (name.length() > 20) {
                    name = name.substring(0, 20);
                }
            }
            profiles.initialize(user.getId(), name);
        }
        return issueTokens(user, newUser);
    }

    private AuthResponse issueTokens(UserAccount user, boolean newUser) {
        byte[] random = new byte[48];
        RANDOM.nextBytes(random);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        refreshSessions.save(new RefreshSession(user.getId(), hash(refreshToken),
                Instant.now().plus(REFRESH_TTL)));
        return new AuthResponse(user.getId(), user.getEmail(), jwt.issue(user), refreshToken,
                "Bearer", JwtService.ACCESS_SECONDS, newUser);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
