package com.sportstore.inventory;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory-imports")
public class InventoryImportRestController {

    private final InventoryImportService importService;

    public InventoryImportRestController(InventoryImportService importService) {
        this.importService = importService;
    }

    @GetMapping
    public List<InventoryImport> listImports() {
        return importService.listImports();
    }

    @GetMapping("/{id}")
    public ResponseEntity<InventoryImport> getImport(@PathVariable Long id) {
        return ResponseEntity.ok(importService.getImport(id));
    }

    @PostMapping
    public ResponseEntity<InventoryImport> createImport(
            @RequestBody InventoryImportService.ImportRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        String createdBy = authentication != null ? authentication.getName() : "admin";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(importService.createImport(request, createdBy, idempotencyKey));
    }
}
