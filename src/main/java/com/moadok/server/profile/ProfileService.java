package com.moadok.server.profile;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {
    private final ProfileRepository profiles;

    @Transactional
    public void initialize(Long userId, String name) {
        if (!profiles.existsById(userId)) {
            profiles.save(new Profile(userId, name, null));
        }
    }
}
