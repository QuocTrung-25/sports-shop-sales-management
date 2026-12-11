package com.sportstore.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class CatalogRestController {

    private final AtomicLong nextId = new AtomicLong(3);
    private final List<SportResponse> products = new ArrayList<>(List.of(
            new SportResponse(1L, "Giày chạy bộ AirRun", "Giày", "Chạy bộ", "42", "SportX", new BigDecimal("1290000")),
            new SportResponse(2L, "Bóng đá ProKick", "Bóng", "Bóng đá", "Size 5", "GoalMaster", new BigDecimal("450000"))
    ));

    @GetMapping
    public List<SportResponse> getProducts() {
        return List.copyOf(products);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SportResponse createProduct(@RequestBody SportRequest request) {
        SportResponse product = new SportResponse(
                nextId.getAndIncrement(),
                request.name(),
                request.type(),
                request.sport(),
                request.size(),
                request.brand(),
                request.price()
        );
        products.add(product);
        return product;
    }

    public record SportRequest(
            String name,
            String type,
            String sport,
            String size,
            String brand,
            BigDecimal price
    ) {
    }

    public record SportResponse(
            Long id,
            String name,
            String type,
            String sport,
            String size,
            String brand,
            BigDecimal price
    ) {
    }
}
