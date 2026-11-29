package com.moadok.server.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class KnownServiceIconsTest {

    @Test
    void matchesSupportedServicesAndAliases() {
        String netflix = KnownServiceIcons.urlFor("Netflix");
        assertTrue(netflix.startsWith("https://thumb.wikimedia.org/"));
        assertEquals(netflix, KnownServiceIcons.urlFor("넷플릭스"));
        assertEquals(KnownServiceIcons.urlFor("DISNEY_PLUS".replace("_PLUS", "+")), KnownServiceIcons.urlFor("Disney+"));
        assertEquals(KnownServiceIcons.urlFor("youtube premium"), KnownServiceIcons.urlFor("YouTube Premium"));
        assertTrue(KnownServiceIcons.find("Claude Pro").orElseThrow().verified());
    }

    @Test
    void unknownServiceHasNoDefaultIcon() {
        assertNull(KnownServiceIcons.urlFor("Alight Motion"));
        assertNull(KnownServiceIcons.urlFor(null));
    }
}
