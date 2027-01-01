package com.sportstore.inventory;

import java.util.List;

import com.sportstore.config.ApiException;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/imports")
public class AdminImportRestController {

    private final InventoryImportService importService;
    private final UserAccountRepository users;

    public AdminImportRestController(InventoryImportService importService, UserAccountRepository users) {
        this.importService = importService;
        this.users = users;
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasRole('ADMIN')")
    public List<String> getSuppliers() {
        return importService.listSuppliers();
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
