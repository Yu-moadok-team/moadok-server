package com.moadok.server.image;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * FN-23: 1차 지원 서비스의 확인된 정사각형 아이콘 (Wikimedia Commons 썸네일 120px).
 * 이름 검색은 엉뚱한 로고(예: "Netflix" → 드라마 로고)를 1순위로 주는 경우가 있어, 지원 서비스는 고정 주소를 씁니다.
 * 앱은 upload/thumb.wikimedia.org 요청에 자체 User-Agent 를 붙여야 합니다 (OkHttp 기본값은 403).
 */
public final class KnownServiceIcons {
    private static final String THUMB = "https://thumb.wikimedia.org/wikipedia/commons/thumb/";
    private static final String FILE = "https://commons.wikimedia.org/wiki/File:";

    private static final Map<String, ServiceIconSearch.Icon> ICONS = Map.of(
            "NETFLIX", icon("7/75/Netflix_icon.svg/120px-Netflix_icon.svg.png", "Netflix_icon.svg"),
            "YOUTUBE_PREMIUM", icon("0/09/YouTube_full-color_icon_%282017%29.svg/120px-YouTube_full-color_icon_%282017%29.svg.png",
                    "YouTube_full-color_icon_(2017).svg"),
            "DISNEY_PLUS", icon("f/fa/Disney_plus_icon.png/120px-Disney_plus_icon.png", "Disney_plus_icon.png"),
            "CLAUDE", icon("b/b0/Claude_AI_symbol.svg/120px-Claude_AI_symbol.svg.png", "Claude_AI_symbol.svg"),
            "GOOGLE_AI", icon("1/1d/Google_Gemini_icon_2025.svg/120px-Google_Gemini_icon_2025.svg.png",
                    "Google_Gemini_icon_2025.svg"),
            "TVING", icon("a/a3/TVING_logo.svg/120px-TVING_logo.svg.png", "TVING_logo.svg"));

    /** 공백·기호를 뺀 소문자 이름 → 서비스 코드 (앱 SupportedService·해지 URL 별칭과 맞춤) */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("netflix", "NETFLIX"), Map.entry("넷플릭스", "NETFLIX"),
            Map.entry("youtubepremium", "YOUTUBE_PREMIUM"), Map.entry("유튜브프리미엄", "YOUTUBE_PREMIUM"),
            Map.entry("youtube", "YOUTUBE_PREMIUM"),
            Map.entry("disney", "DISNEY_PLUS"), Map.entry("disneyplus", "DISNEY_PLUS"),
            Map.entry("디즈니플러스", "DISNEY_PLUS"),
            Map.entry("claude", "CLAUDE"), Map.entry("claudepro", "CLAUDE"), Map.entry("claudemax", "CLAUDE"),
            Map.entry("클로드", "CLAUDE"),
            Map.entry("googleai", "GOOGLE_AI"), Map.entry("googleaipro", "GOOGLE_AI"),
            Map.entry("googleaiultra", "GOOGLE_AI"), Map.entry("gemini", "GOOGLE_AI"),
            Map.entry("구글ai", "GOOGLE_AI"), Map.entry("제미나이", "GOOGLE_AI"),
            Map.entry("tving", "TVING"), Map.entry("티빙", "TVING"));

    private KnownServiceIcons() {}

    public static Optional<ServiceIconSearch.Icon> find(String serviceName) {
        if (serviceName == null) {
            return Optional.empty();
        }
        // "Disney+" → "disney", "YouTube Premium" → "youtubepremium"
        String key = serviceName.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
        return Optional.ofNullable(ALIASES.get(key)).map(ICONS::get);
    }

    /** 저장된 아이콘이 없을 때 응답에 채울 기본 아이콘 주소 */
    public static String urlFor(String serviceName) {
        return find(serviceName).map(ServiceIconSearch.Icon::imageUrl).orElse(null);
    }

    private static ServiceIconSearch.Icon icon(String thumbPath, String fileName) {
        return new ServiceIconSearch.Icon(THUMB + thumbPath, FILE + fileName, true);
    }
}
