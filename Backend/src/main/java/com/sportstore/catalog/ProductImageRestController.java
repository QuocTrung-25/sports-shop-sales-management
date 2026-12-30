package com.sportstore.catalog;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/uploads/images")
public class ProductImageRestController {

    private final ProductImageStorageService images;

    public ProductImageRestController(ProductImageStorageService images) {
        this.images = images;
    }

    @PostMapping
    public ImageResponse upload(@RequestPart("image") MultipartFile image) {
        return new ImageResponse(images.store(image));
    }

    public record ImageResponse(String imageUrl) {
    }
}
