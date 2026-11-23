package com.moadok.server.auth;

import com.moadok.server.common.exception.BusinessException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GoogleIdentityVerifierTest {
    private Jwt verifiedJwt(String issuer, List<String> audience, boolean emailVerified) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer(issuer)
                .subject("sub-123")
                .audience(audience)
                .issuedAt(now.minusSeconds(15))
                .expiresAt(now.plusSeconds(300))
                .claim("email_verified", emailVerified)
                .claim("email", "user@gmail.com")
                .claim("name", "사용자")
                .build();
    }

    @Test
    void verifiedIdentityAccepted() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("token")).thenReturn(verifiedJwt(
                "https://accounts.google.com", List.of("android-web-client-id"), true));
        GoogleIdentityVerifier verifier = new GoogleIdentityVerifier("android-web-client-id", decoder);

        GoogleIdentityVerifier.GoogleIdentity account = verifier.verify("token");
        assertEquals("sub-123", account.subject());
        assertEquals("user@gmail.com", account.email());
    }

    @Test
    void wrongAudienceRejected() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("token")).thenReturn(verifiedJwt(
                "https://accounts.google.com", List.of("other-client"), true));
        assertThrows(BusinessException.class,
                () -> new GoogleIdentityVerifier("android-web-client-id", decoder).verify("token"));
    }

    @Test
    void unverifiedEmailRejected() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("token")).thenReturn(verifiedJwt(
                "https://accounts.google.com", List.of("android-web-client-id"), false));
        assertThrows(BusinessException.class,
                () -> new GoogleIdentityVerifier("android-web-client-id", decoder).verify("token"));
    }

    @Test
    void wrongIssuerRejected() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("token")).thenReturn(verifiedJwt(
                "https://not-google.example", List.of("android-web-client-id"), true));
        assertThrows(BusinessException.class,
                () -> new GoogleIdentityVerifier("android-web-client-id", decoder).verify("token"));
    }

    @Test
    void expiredTokenRejected() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256")
                .issuer("https://accounts.google.com").subject("sub-123")
                .audience(List.of("android-web-client-id"))
                .issuedAt(now.minusSeconds(1200))
                .expiresAt(now.minusSeconds(600))
                .claim("email_verified", true).claim("email", "user@gmail.com").build();
        when(decoder.decode("token")).thenReturn(jwt);
        assertThrows(BusinessException.class,
                () -> new GoogleIdentityVerifier("android-web-client-id", decoder).verify("token"));
    }

    @Test
    void decoderSignatureFailureRejected() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("token")).thenThrow(new JwtException("invalid signature"));
        assertThrows(BusinessException.class,
                () -> new GoogleIdentityVerifier("android-web-client-id", decoder).verify("token"));
    }

    @Test
    void missingClientIdRejected() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        assertThrows(BusinessException.class,
                () -> new GoogleIdentityVerifier("", decoder).verify("token"));
        verifyNoInteractions(decoder);
    }
}
