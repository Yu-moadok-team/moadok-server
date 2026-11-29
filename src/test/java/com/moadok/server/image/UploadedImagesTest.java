package com.moadok.server.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class UploadedImagesTest {
    private static final UUID ID = UUID.fromString("3f2b0c1e-0000-4000-8000-000000000001");

    @Test
    void readsIdFromUploadedImagePath() {
        assertEquals(ID, UploadedImages.idOf("/api/images/" + ID).orElseThrow());
        assertEquals(ID, UploadedImages.idOf("http://10.0.2.2:8080/api/images/" + ID).orElseThrow());
    }

    @Test
    void ignoresExternalOrInvalidIcons() {
        assertTrue(UploadedImages.idOf("https://thumb.wikimedia.org/a.png").isEmpty());
        assertTrue(UploadedImages.idOf("/api/images/not-a-uuid").isEmpty());
        assertTrue(UploadedImages.idOf("/api/images/" + ID + "/../x").isEmpty());
        assertTrue(UploadedImages.idOf(null).isEmpty());
    }
}
