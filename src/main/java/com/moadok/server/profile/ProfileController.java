package com.moadok.server.profile;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import com.moadok.server.image.ImageStorage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class ProfileController {
    private final ProfileRepository profiles;
    private final ImageStorage images;
    private final ProfileService profileService;

    @GetMapping
    public ProfileResponse get(Principal principal) {
        return profiles.findById(userId(principal))
                .map(ProfileResponse::from)
                .orElse(new ProfileResponse(null, null));
    }

    @PutMapping
    public ProfileResponse update(Principal principal, @Valid @RequestBody ProfileRequest request) {
        Long id = userId(principal);
        if (request.imageId() != null) {
            images.read(request.imageId());
        }
        // 사진을 바꾸거나 지우면 이전 사진 파일 정리 (FN-20)
        Profile profile = profileService.update(id, request.name().strip(), request.imageId());
        return ProfileResponse.from(profile);
    }

    private static Long userId(Principal principal) {
        if (principal != null) {
            try {
                long id = Long.parseLong(principal.getName());
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException ignored) {
                // 인증 계층이 사용자 ID를 Principal 이름으로 제공해야 합니다.
            }
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }

    public record ProfileRequest(
            @NotBlank(message = "이름을 입력하십시오")
            @Size(max = 20, message = "이름은 20자 이하여야 합니다")
            String name,
            UUID imageId) {}

    public record ProfileResponse(String name, String imageUrl) {
        static ProfileResponse from(Profile profile) {
            UUID id = profile.getImageId();
            return new ProfileResponse(profile.getName(), id == null ? null : "/api/images/" + id);
        }
    }
}
