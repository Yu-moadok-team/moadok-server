package com.moadok.server.image;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import java.io.IOException;
import java.net.URI;
import java.security.Principal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class ImageController {
    private final ImageStorage storage;

    @PostMapping(value = "/api/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageResponse> upload(@RequestPart("file") MultipartFile file,
                                                Principal principal) throws IOException {
        if (principal == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        UUID id = storage.save(file);
        String imageUrl = "/api/images/" + id;
        return ResponseEntity.created(URI.create(imageUrl)).body(new ImageResponse(id, imageUrl));
    }

    @GetMapping(value = "/api/images/{id}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<Resource> read(@PathVariable String id) {
        UUID imageId;
        try {
            imageId = UUID.fromString(id);
            if (!imageId.toString().equalsIgnoreCase(id)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header("X-Content-Type-Options", "nosniff")
                .body(storage.read(imageId));
    }

    public record ImageResponse(UUID id, String imageUrl) {}
}
