package com.sportstore.catalog;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/brands")
public class BrandRestController {
    private final BrandRepository brands;

    public BrandRestController(BrandRepository brands) {
        this.brands = brands;
    }

    @GetMapping
    public List<String> getBrands() {
        return brands.findAll(Sort.by("name")).stream().map(Brand::getName).toList();
    }
}
