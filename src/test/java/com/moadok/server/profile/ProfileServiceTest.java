package com.moadok.server.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.moadok.server.image.ImageStorage;
import com.moadok.server.subscription.repository.SubscriptionRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FN-20: 프로필 사진 교체·삭제 시 이전 사진 파일 정리 */
class ProfileServiceTest {
    private final ProfileRepository profiles = mock(ProfileRepository.class);
    private final ImageStorage images = mock(ImageStorage.class);
    private final SubscriptionRepository subscriptions = mock(SubscriptionRepository.class);
    private final ProfileService service = new ProfileService(profiles, images, subscriptions);

    private final UUID oldImage = UUID.randomUUID();
    private final UUID newImage = UUID.randomUUID();

    private void existing(UUID imageId) {
        when(profiles.findById(1L)).thenReturn(Optional.of(new Profile(1L, "이름", imageId)));
        when(profiles.save(any(Profile.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void replacingPhotoDeletesUnusedOldFile() {
        existing(oldImage);
        Profile saved = service.update(1L, "새이름", newImage);

        assertEquals(newImage, saved.getImageId());
        verify(images).delete(oldImage);
        verify(images, never()).delete(newImage);
    }

    @Test
    void removingPhotoDeletesOldFile() {
        existing(oldImage);
        service.update(1L, "이름", null);
        verify(images).delete(oldImage);
    }

    @Test
    void keepingSamePhotoDeletesNothing() {
        existing(oldImage);
        service.update(1L, "이름만 변경", oldImage);
        verify(images, never()).delete(any());
    }

    @Test
    void firstPhotoDeletesNothing() {
        existing(null);
        service.update(1L, "이름", newImage);
        verify(images, never()).delete(any());
    }

    @Test
    void keepsFileStillUsedByAnotherProfile() {
        // 이미지 주소는 공개라 다른 사용자가 같은 id 를 지정했을 수 있음 → 남의 사진을 지우면 안 됨
        existing(oldImage);
        when(profiles.countByImageId(oldImage)).thenReturn(1L);
        service.update(1L, "이름", newImage);
        verify(images, never()).delete(any());
    }

    @Test
    void keepsFileUsedAsSubscriptionIcon() {
        existing(oldImage);
        when(subscriptions.existsByIconUrlContaining(oldImage.toString())).thenReturn(true);
        service.update(1L, "이름", newImage);
        verify(images, never()).delete(any());
    }

    @Test
    void fileCleanupFailureDoesNotFailProfileUpdate() {
        existing(oldImage);
        org.mockito.Mockito.doThrow(new IllegalStateException("디스크 오류")).when(images).delete(oldImage);
        Profile saved = service.update(1L, "새이름", newImage);
        assertEquals("새이름", saved.getName());
    }

    @Test
    void accountDeletionStillRemovesUnusedPhoto() {
        existing(oldImage);
        service.deleteForUser(1L);
        verify(profiles).delete(any(Profile.class));
        verify(images).delete(oldImage);
    }
}
