package com.moadok.server.profile;

import com.moadok.server.image.ImageStorage;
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

    @Transactional
    public void initialize(Long userId, String name) {
        if (!profiles.existsById(userId)) {
            profiles.save(new Profile(userId, name, null));
        }
    }

    @Transactional
    public void deleteForUser(Long userId) {
        profiles.findById(userId).ifPresent(profile -> {
            UUID imageId = profile.getImageId();
            profiles.delete(profile);
            profiles.flush();
            // Only remove the image file if nobody else references the same image.
            if (imageId != null && profiles.countByImageId(imageId) == 0L) {
                // Never delete the physical file before the database transaction commits.
                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            try {
                                images.delete(imageId);
                            } catch (RuntimeException ex) {
                                // The account has already been deleted; report file cleanup failure separately.
                                log.error("프로필 이미지 사후 삭제 실패: {}", imageId, ex);
                            }
                        }
                    });
                } else {
                    images.delete(imageId);
                }
            }
        });
    }
}
