package com.sportstore.inventory;

import java.util.List;

import com.sportstore.config.ApiException;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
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
    private final UserAccountRepository users;

    public InventoryImportRestController(InventoryImportService importService, UserAccountRepository users) {
        this.importService = importService;
        this.users = users;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<InventoryImport> listImports() {
        return importService.listImports();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<InventoryImport> getImport(@PathVariable Long id) {
        return ResponseEntity.ok(importService.getImport(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<InventoryImport> createImport(
            @RequestBody InventoryImportService.ImportRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        if (authentication == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập để lập phiếu nhập.");
        }
        var user = users.findByUsername(authentication.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Không tìm thấy tài khoản đăng nhập."));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(importService.createImport(request, user.getId(), user.getUsername(), idempotencyKey));
    }
}
