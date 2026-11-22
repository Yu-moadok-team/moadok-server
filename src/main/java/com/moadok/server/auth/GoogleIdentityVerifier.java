package com.moadok.server.auth;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/** Google ID token 서명 및 issuer/audience/email_verified 검증. */
@Component
public class GoogleIdentityVerifier {
    private static final List<String> ALLOWED_ISSUERS =
            List.of("https://accounts.google.com", "accounts.google.com");

    private final String clientId;
    private final JwtDecoder decoder;
    
    @Autowired
    public GoogleIdentityVerifier(@Value("${moadok.auth.google-client-id:}") String clientId) {
        this(clientId, NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .jwsAlgorithm(SignatureAlgorithm.RS256).build());
    }

    // 테스트에서 검증된 토큰/실패 토큰을 네트워크 없이 주입하기 위한 생성자
    GoogleIdentityVerifier(String clientId, JwtDecoder decoder) {
        this.clientId = clientId;
        this.decoder = decoder;
    }

    public GoogleIdentity verify(String idToken) {
        if (clientId == null || clientId.isBlank() || idToken == null || idToken.isBlank()) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED, "Google 로그인을 설정하거나 다시 시도해 주세요");
        }
        try {
            // NimbusJwtDecoder: Google 공개키로 서명 검증, 만료 시간 검증
            Jwt jwt = decoder.decode(idToken);
            String issuer = jwt.getIssuer() == null ? "" : jwt.getIssuer().toString();
            Instant expiry = jwt.getExpiresAt();
            if (!ALLOWED_ISSUERS.contains(issuer)
                    || jwt.getAudience() == null || !jwt.getAudience().contains(clientId)
                    || !Boolean.TRUE.equals(jwt.getClaim("email_verified"))
                    || expiry == null || !expiry.isAfter(Instant.now())) {
                throw new BusinessException(ErrorCode.LOGIN_FAILED);
            }
            String sub = jwt.getSubject();
            String email = jwt.getClaimAsString("email");
            if (sub == null || sub.isBlank() || email == null || email.isBlank()) {
                throw new BusinessException(ErrorCode.LOGIN_FAILED);
            }
            return new GoogleIdentity(sub, email, jwt.getClaimAsString("name"));
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
    }

    public record GoogleIdentity(String subject, String email, String name) {}
}
