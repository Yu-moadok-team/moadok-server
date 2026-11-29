package com.moadok.server.profile;

import com.moadok.server.image.ImageStorage;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class ProfileService {
    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);
    private final ProfileRepository profiles;
    private final ImageStorage images;
    private final SubscriptionRepository subscriptions;

    @Transactional
    public void initialize(Long userId, String name) {
        if (!profiles.existsById(userId)) {
            profiles.save(new Profile(userId, name, null));
        }
    }

    /**
     * FN-20 프로필 저장. 사진을 바꾸거나 지우면 이전 사진 파일은 더 이상 아무도 쓰지 않을 때만 삭제합니다.
     * (이미지 id 는 공개 주소라 다른 사용자가 같은 id 를 프로필로 지정했을 수 있음)
     */
    @Transactional
    public Profile update(Long userId, String name, UUID imageId) {
        UUID previous = profiles.findById(userId).map(Profile::getImageId).orElse(null);
        Profile saved = profiles.save(new Profile(userId, name, imageId));
        if (previous != null && !Objects.equals(previous, imageId)) {
            profiles.flush();
            deleteUploadedImageIfUnused(previous);
        }
        return saved;
    }

    @Transactional
    public void deleteForUser(Long userId) {
        profiles.findById(userId).ifPresent(profile -> {
            UUID imageId = profile.getImageId();
            profiles.delete(profile);
            profiles.flush();
            if (imageId != null) {
                deleteUploadedImageIfUnused(imageId);
            }
        });
    }

    /**
     * 업로드 이미지(프로필 사진·구독 아이콘 공통)를 다른 프로필·구독 아이콘이 참조하지 않으면 DB 커밋이 끝난 뒤 파일 삭제.
     * 이미지 주소는 공개라 다른 사용자가 같은 id 를 쓰고 있을 수 있으므로 반드시 참조를 확인한다.
     * 호출 전에 변경(삭제·주소 교체)을 flush 해야 참조 확인이 정확하다.
     */
    public void deleteUploadedImageIfUnused(UUID imageId) {
        if (profiles.countByImageId(imageId) > 0
                || subscriptions.existsByIconUrlContaining(imageId.toString())) {
            return;
        }
        // Never delete the physical file before the database transaction commits.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteQuietly(imageId);
                }
            });
        } else {
            deleteQuietly(imageId);
        }
    }

    private void deleteQuietly(UUID imageId) {
        try {
            images.delete(imageId);
        } catch (RuntimeException ex) {
            // 프로필 변경·탈퇴는 이미 끝났으므로 파일 정리 실패만 따로 기록
            log.error("프로필 이미지 사후 삭제 실패: {}", imageId, ex);
        }
    }
}
