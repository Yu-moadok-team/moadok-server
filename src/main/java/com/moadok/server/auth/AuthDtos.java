package com.moadok.server.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record SignUpRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(
                    regexp = "^(?=.*[A-Za-z])(?=.*[0-9]).{8,72}$",
                    message = "비밀번호는 8~72자이며 영문과 숫자를 포함해야 합니다"
            ) String password,
            @NotBlank String passwordConfirm,
            @NotBlank @Size(max = 20) String name
    ) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}
  
    public record GoogleLoginRequest(@NotBlank String idToken) {}

    public record AuthResponse(Long userId, String email,
                               String accessToken, String refreshToken,
                               String tokenType, long expiresIn, boolean newUser) {}
}
