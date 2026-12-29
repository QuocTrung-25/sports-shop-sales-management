package com.sportstore.catalog;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteRestController {
    private final JdbcTemplate jdbc;

    public FavoriteRestController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<FavoriteProduct> list(Principal principal,
            @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return findFavorites(requireSessionAccount(principal, expectedAccount));
    }

    @PostMapping("/{productId}")
    @Transactional
    public List<FavoriteProduct> add(Principal principal, @PathVariable UUID productId,
            @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        String accountId = requireSessionAccount(principal, expectedAccount);
        String id = productId.toString();
        jdbc.update("""
                INSERT INTO favorite_products (user_id, product_id)
                SELECT ?, p.id FROM products p WHERE p.id = ? AND p.is_active = TRUE
                ON DUPLICATE KEY UPDATE product_id = favorite_products.product_id
                """, accountId, id);
        List<FavoriteProduct> favorites = findFavorites(accountId);
        if (favorites.stream().noneMatch(product -> id.equalsIgnoreCase(product.id()))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sản phẩm không còn được bán.");
        }
        return favorites;
    }

    @DeleteMapping("/{productId}")
    @Transactional
    public List<FavoriteProduct> remove(Principal principal, @PathVariable UUID productId,
            @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        String accountId = requireSessionAccount(principal, expectedAccount);
        jdbc.update("DELETE FROM favorite_products WHERE user_id = ? AND product_id = ?", accountId, productId.toString());
        return findFavorites(accountId);
    }

    private List<FavoriteProduct> findFavorites(String accountId) {
        return jdbc.query("""
                SELECT p.id, p.name, p.brand, p.base_price, p.image_url, p.is_active
                FROM favorite_products f JOIN products p ON p.id = f.product_id
                WHERE f.user_id = ?
                ORDER BY f.created_at DESC, p.id
                """, (row, index) -> new FavoriteProduct(
                row.getString("id"), row.getString("name"), row.getString("brand"),
                row.getBigDecimal("base_price"), row.getString("image_url"), row.getBoolean("is_active")), accountId);
    }

    public record FavoriteProduct(String id, String name, String brand, BigDecimal basePrice,
                                  String imageUrl, boolean active) {}
}
