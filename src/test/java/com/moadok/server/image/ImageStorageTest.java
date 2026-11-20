package com.moadok.server.image;

import com.moadok.server.common.exception.BusinessException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class ImageStorageTest {
    @TempDir
    Path directory;

    @Test
    void servesValidImageAndRejectsDisguisedText() throws Exception {
        ImageStorage storage = new ImageStorage(directory.toString(), 5242880);
        MockMultipartFile invalid = new MockMultipartFile("file", "invalid.png", "image/png",
                new byte[] {1, 2, 3});
        assertThrows(BusinessException.class, () -> storage.save(invalid));

        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 3, BufferedImage.TYPE_INT_ARGB), "png", png);
        var id = storage.save(new MockMultipartFile("file", "valid.png", "image/png", png.toByteArray()));
        try (var stream = storage.read(id).getInputStream()) {
            assertEquals(3, ImageIO.read(stream).getHeight());
        }
    }
}
