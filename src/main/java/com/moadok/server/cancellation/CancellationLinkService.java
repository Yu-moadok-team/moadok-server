package com.moadok.server.cancellation;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class CancellationLinkService {

    public static final String GOOGLE_PLAY_URL =
            "https://play.google.com/store/account/subscriptions";

    private static final List<CancellationLinkResponse> LINKS = List.of(
            new CancellationLinkResponse(
                    "NETFLIX",
                    "Netflix",
                    "https://www.netflix.com/cancelplan"
            ),
            new CancellationLinkResponse(
                    "YOUTUBE_PREMIUM",
                    "YouTube Premium",
                    "https://www.youtube.com/paid_memberships"
            ),
            new CancellationLinkResponse(
                    "DISNEY_PLUS",
                    "Disney+",
                    "https://www.disneyplus.com/account"
            ),
            new CancellationLinkResponse(
                    "CLAUDE",
                    "Claude",
                    "https://claude.ai/settings/billing"
            ),
            new CancellationLinkResponse(
                    "GOOGLE_AI",
                    "Google AI",
                    "https://one.google.com/settings"
            )
    );

    public List<CancellationLinkResponse> findAll(
            boolean viaGooglePlay) {

        return LINKS.stream()
                .map(link -> viaGooglePlay ? googlePlay(link) : link)
                .toList();
    }

    public CancellationLinkResponse findOne(
            String serviceCode,
            boolean viaGooglePlay) {

        String key = normalize(serviceCode);

        return LINKS.stream()
                .filter(link -> link.serviceCode().equals(key))
                .findFirst()
                .map(link -> viaGooglePlay ? googlePlay(link) : link)
                .orElse(new CancellationLinkResponse(
                        key,
                        serviceCode,
                        null
                ));
    }

    private static CancellationLinkResponse googlePlay(
            CancellationLinkResponse link) {

        return new CancellationLinkResponse(
                link.serviceCode(),
                link.serviceName(),
                GOOGLE_PLAY_URL
        );
    }

    private static String normalize(String value) {

        String key = value.strip()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');

        return switch (key) {
            case "넷플릭스" -> "NETFLIX";
            case "유튜브_프리미엄", "YOUTUBE" -> "YOUTUBE_PREMIUM";
            case "디즈니+", "DISNEY+", "DISNEYPLUS" -> "DISNEY_PLUS";
            case "클로드" -> "CLAUDE";
            case "구글_AI", "GOOGLE_ONE" -> "GOOGLE_AI";
            default -> key;
        };
    }
}
