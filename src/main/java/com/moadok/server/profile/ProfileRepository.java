package com.moadok.server.profile;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProfileRepository extends JpaRepository<Profile, Long> {
    long countByImageId(java.util.UUID imageId);
}
