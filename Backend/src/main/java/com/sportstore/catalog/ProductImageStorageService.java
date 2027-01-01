package com.sportstore.catalog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

import com.sportstore.config.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageStorageService {

    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif");

    private final Path imageDirectory;

    public ProductImageStorageService(@Value("${sportstore.upload.image-dir:uploads/images}") String imageDirectory) {
        this.imageDirectory = Path.of(imageDirectory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chưa chọn ảnh sản phẩm.");
        }
        if (image.getSize() > MAX_IMAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ảnh sản phẩm không được vượt quá 5 MB.");
        }
        String extension = IMAGE_TYPES.get(image.getContentType());
        if (extension == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chỉ chấp nhận ảnh JPEG, PNG, WebP hoặc GIF.");
        }

        String filename = UUID.randomUUID() + extension;
        try (var input = image.getInputStream()) {
            Files.createDirectories(imageDirectory);
            Files.copy(input, imageDirectory.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể lưu ảnh sản phẩm.");
        }
        return "/images/" + filename;
    }

    public String resourceLocation() {
        String location = imageDirectory.toUri().toString();
        return location.endsWith("/") ? location : location + "/";
    }
}
