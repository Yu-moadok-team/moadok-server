package com.moadok.server.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "user_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Profile {
    @Id
    private Long userId;

    @Column(nullable = false, length = 20)
    private String name;

    @Column
    private UUID imageId;

    Profile(Long userId, String name, UUID imageId) {
        this.userId = userId;
        this.name = name;
        this.imageId = imageId;
    }
}
