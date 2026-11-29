package com.moadok.server.image;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 구독 아이콘 주소 중 우리 서버에 올린 이미지("/api/images/{id}")를 알아보는 도우미 (FN-23) */
public final class UploadedImages {
    private static final Pattern PATH = Pattern.compile("/api/images/([0-9a-fA-F-]{36})$");

    private UploadedImages() {}

    /** "/api/images/{uuid}" (앞에 서버 주소가 붙어도 됨) → uuid. 외부 이미지·잘못된 값이면 empty */
    public static Optional<UUID> idOf(String iconUrl) {
        if (iconUrl == null) {
            return Optional.empty();
        }
        Matcher matcher = PATH.matcher(iconUrl.strip());
        if (!matcher.find()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(matcher.group(1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
