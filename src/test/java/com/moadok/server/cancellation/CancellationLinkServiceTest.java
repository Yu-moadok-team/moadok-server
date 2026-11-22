package com.moadok.server.cancellation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CancellationLinkServiceTest {

    private final CancellationLinkService links =
            new CancellationLinkService();

    @Test
    void hasFiveServices() {
        assertEquals(5, links.findAll(false).size());

        assertEquals(
                "NETFLIX",
                links.findAll(false).get(0).serviceCode()
        );
    }

    @Test
    void unknownServiceHasNullUrl() {
        assertNull(
                links.findOne("unknown service", false)
                        .cancellationUrl()
        );
    }

    @Test
    void unknownServiceHasNoGooglePlayUrl() {
        assertNull(
                links.findOne("UNKNOWN", true)
                        .cancellationUrl()
        );
    }

    @Test
    void googlePlayRouteOverridesDirectLink() {
        assertEquals(
                CancellationLinkService.GOOGLE_PLAY_URL,
                links.findOne("NETFLIX", true)
                        .cancellationUrl()
        );
    }

    @Test
    void supportsKoreanAlias() {
        assertEquals(
                "NETFLIX",
                links.findOne("넷플릭스", false)
                        .serviceCode()
        );
    }
}
