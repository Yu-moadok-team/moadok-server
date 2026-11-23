package com.moadok.server.image;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageStorage {
    private static final long MAX_PIXELS = 16_000_000;
    private final Path directory;
    private final long maxBytes;

    public ImageStorage(@Value("${moadok.images.directory:uploads/images}") String directory,
                        @Value("${moadok.images.max-bytes:5242880}") long maxBytes) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    public UUID save(MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > maxBytes) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        BufferedImage image;
        try (InputStream input = file.getInputStream();
             var imageInput = new MemoryCacheImageInputStream(input)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName();
                if (!(format.equalsIgnoreCase("png") || format.equalsIgnoreCase("jpeg"))
                        || (long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new BusinessException(ErrorCode.INVALID_INPUT);
                }
                image = reader.read(0);
            } catch (IOException e) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            } finally {
                reader.dispose();
            }
        }

        UUID id = UUID.randomUUID();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "upload-", ".tmp");
        try {
            if (!ImageIO.write(image, "png", temporary.toFile())) {
                throw new IOException("PNG 인코더를 찾을 수 없습니다");
            }
            Files.move(temporary, path(id), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return id;
    }

    public Resource read(UUID id) {
        Path path = path(id);
        if (!Files.isRegularFile(path)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return new FileSystemResource(path);
    }

    /** Deletes an unreferenced image after its owning profile is deleted. */
    public void delete(UUID id) {
        try {
            Files.deleteIfExists(path(id));
        } catch (IOException e) {
            throw new IllegalStateException("프로필 이미지 파일 삭제 실패", e);
        }
    }

    private Path path(UUID id) {
        return directory.resolve(id + ".png");
    }
}
