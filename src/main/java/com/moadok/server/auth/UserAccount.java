package com.moadok.server.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(length = 100)
    private String passwordHash;

    @Column(length = 255, unique = true)
    private String googleSubject;

    @Column(nullable = false)
    private int tokenVersion;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public UserAccount(String email, String passwordHash) {
        this(email, passwordHash, null);
    }

    public UserAccount(String email, String passwordHash, String googleSubject) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.googleSubject = googleSubject;
        this.tokenVersion = 0;
    }
  
  public void revokeSessions() {
        tokenVersion++;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0);
    }
}
