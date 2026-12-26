package com.sportstore;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportCatalog;
import com.sportstore.catalog.SportCatalogItem;
import com.sportstore.catalog.Sport;
import com.sportstore.catalog.SportRepository;
import com.sportstore.catalog.SportProduct;
import com.sportstore.config.ApiException;
import com.sportstore.inventory.InventoryImportService;
import com.sportstore.inventory.InventoryService;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private SportCatalog sportCatalog;

    @Autowired
    private UniqueInventory<UniqueInventoryItem> uniqueInventory;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private SportRepository sportRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String sellerToken;

    @BeforeEach
    void setupTokens() throws Exception {
        if (adminToken == null) {
            createTestAccount("admin", "ROLE_ADMIN");
            createTestAccount("seller", "ROLE_SELLER");
            createTestSport("Chạy bộ");
            createTestSport("Gym");
            prepareReportTables();
            adminToken = loginAndGetToken("admin", "123456");
            sellerToken = loginAndGetToken("seller", "123456");
            seedInventoryVariants();
        }
    }

    private void prepareReportTables() {
        jdbcTemplate.execute("ALTER TABLE inventory_import_items ALTER COLUMN subtotal SET DEFAULT 0");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS orders (
                    id BIGINT PRIMARY KEY,
                    status VARCHAR(20) NOT NULL,
                    channel VARCHAR(20) NOT NULL,
                    total_amount DECIMAL(15, 2) NOT NULL,
                    created_at TIMESTAMP NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS order_items (
                    order_id BIGINT NOT NULL,
                    variant_id BIGINT NOT NULL,
                    product_name_snapshot VARCHAR(200) NOT NULL,
                    quantity INT NOT NULL,
                    line_total DECIMAL(15, 2) NOT NULL
                )
                """);
    }

    private void createTestAccount(String username, String role) {
        if (userRepository.findByUsername(username).isPresent()) return;
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setEmail(username + "@test.local");
        user.setFullName(username);
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode("123456"));
        userRepository.save(user);
    }

    private void createTestSport(String name) {
        if (sportRepository.findByNameIgnoreCase(name).isPresent()) return;
        Sport sport = new Sport();
        sport.setName(name);
        sportRepository.save(sport);
    }

    private void seedInventoryVariants() throws Exception {
        String payload = """
                {
                  "name": "Admin integration seed",
                  "type": "EQUIPMENT",
                  "sport": "Chạy bộ",
                  "brand": "Test",
                  "basePrice": 1000,
                  "variants": [
                    { "sizeLabel": "A", "stock": 2 },
                    { "sizeLabel": "B", "stock": 3 }
                  ]
                }
                """;
        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginPayload(username, password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private int readSalespointStock(ProductVariant variant) {
        assertThat(variant.getSalespointProductId()).isNotBlank();
        UniqueInventoryItem item = uniqueInventory
                .findByProductIdentifier(ProductIdentifier.of(variant.getSalespointProductId()))
                .orElseThrow();
        return item.getQuantity().getAmount().intValue();
    }

    @Test
    void createValidProduct_integratesSalespointCatalogAndInventory_andPreservesVariantIdsOnUpdate() throws Exception {
        String payload = """
                {
                  "name": "Giày Test Pro",
                  "type": "EQUIPMENT",
                  "sport": "Chạy bộ",
                  "brand": "SportX",
                  "basePrice": 500000,
                  "variants": [
                    { "sizeLabel": "40", "priceOverride": 500000, "stock": 10 },
                    { "sizeLabel": "41", "priceOverride": 520000, "stock": 5 }
                  ]
                }
                """;

        MvcResult createRes = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.variants.length()").value(2))
                .andReturn();

        SportProduct created = objectMapper.readValue(createRes.getResponse().getContentAsString(), SportProduct.class);
        ProductVariant responseVariant1 = created.getVariants().get(0);
        ProductVariant responseVariant2 = created.getVariants().get(1);
        Long variant1Id = responseVariant1.getId();
        Long variant2Id = responseVariant2.getId();
        ProductVariant v1 = variantRepository.findById(variant1Id).orElseThrow();
        ProductVariant v2 = variantRepository.findById(variant2Id).orElseThrow();

        // Verify Salespoint Catalog & UniqueInventory entries were created
        assertThat(responseVariant1.getSku()).matches("SP\\d{3,}-40");
        assertThat(responseVariant2.getSku()).matches("SP\\d{3,}-41");
        SportCatalogItem spItem1 = sportCatalog.findBySkuIgnoreCase(responseVariant1.getSku()).orElseThrow();
        assertThat(spItem1.getName()).contains("Giày Test Pro");
        assertThat(spItem1.getCategories().toList()).contains("EQUIPMENT", "Chạy bộ", "SportX");
        assertThat(readSalespointStock(v1)).isEqualTo(10);
        assertThat(readSalespointStock(v2)).isEqualTo(5);

        // Update product preserving variant IDs and syncing Salespoint Catalog + UniqueInventory
        created.setName("Giày Test Pro V2");
        created.setSport("Gym");
        created.getVariants().get(0).setStock(15);

        MvcResult updateRes = mockMvc.perform(put("/api/products/" + created.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(created)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Giày Test Pro V2"))
                .andExpect(jsonPath("$.variants[0].stock").value(15))
                .andReturn();

        SportProduct updated = objectMapper.readValue(updateRes.getResponse().getContentAsString(), SportProduct.class);
        assertThat(updated.getVariants().get(0).getId()).isEqualTo(variant1Id);
        assertThat(updated.getVariants().get(1).getId()).isEqualTo(variant2Id);
        assertThat(sportCatalog.findById(ProductIdentifier.of(v1.getSalespointProductId())).orElseThrow().getName())
                .contains("Giày Test Pro V2");
        assertThat(readSalespointStock(variantRepository.findById(variant1Id).orElseThrow())).isEqualTo(15);

        // Deactivate product (DELETE -> active=false -> 204, then GET -> 404)
        mockMvc.perform(delete("/api/products/" + created.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/" + created.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void autoGeneratesUniqueSku_andRejectsNegativePrice_andNegativeStock() throws Exception {
        String validPayload = """
                {
                  "name": "Áo Test SKU",
                  "type": "CLOTHING",
                  "sport": "Gym",
                  "brand": "Flex",
                  "basePrice": 200000,
                  "variants": [
                    { "sizeLabel": "M", "priceOverride": 200000, "stock": 5 }
                  ]
                }
                """;

        MvcResult firstCreate = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode firstCreated = objectMapper.readTree(firstCreate.getResponse().getContentAsString());
        String generatedSku = firstCreated.get("variants").get(0).get("sku").asText();

        MvcResult secondCreate = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isCreated())
                .andReturn();
        String secondGeneratedSku = objectMapper.readTree(secondCreate.getResponse().getContentAsString())
                .get("variants").get(0).get("sku").asText();
        assertThat(generatedSku).isNotEqualTo(secondGeneratedSku);
        assertThat(generatedSku).matches("SP\\d{3,}-M");
        assertThat(secondGeneratedSku).matches("SP\\d{3,}-M");

        // Negative price -> 400
        String negativePricePayload = """
                {
                  "name": "SP Giá Âm",
                  "basePrice": -100,
                  "variants": []
                }
                """;
        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(negativePricePayload))
                .andExpect(status().isBadRequest());

        // Negative stock -> 400
        Long existingVariantId = firstCreated.get("variants").get(0).get("id").asLong();
        ProductVariant existing = variantRepository.findById(existingVariantId).orElseThrow();
        mockMvc.perform(put("/api/inventory/" + existing.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .param("stock", "-1"))
                .andExpect(status().isBadRequest());

        // Deducting more than available stock via Seller backend service -> 409
        assertThatThrownBy(() -> inventoryService.deductStock(existing.getId(), 999, "TEST_OVER_DEDUCT"))
                .isInstanceOf(ApiException.class);
        assertThat(readSalespointStock(existing)).isEqualTo(5);
    }

    @Test
    void importMultipleVariants_updatesSalespointInventory_andRollbackOnInvalidLine() throws Exception {
        List<ProductVariant> all = variantRepository.findAll();
        assertThat(all.size()).isGreaterThanOrEqualTo(2);
        ProductVariant v1 = all.get(0);
        ProductVariant v2 = all.get(1);
        int initial1 = readSalespointStock(v1);
        int initial2 = readSalespointStock(v2);

        // Valid multi-item import
        String reqId = "REQ-" + System.nanoTime();
        var validImport = new InventoryImportService.ImportRequest(
                "Sport Supplier",
                "Batch test",
                reqId,
                List.of(
                        new InventoryImportService.ImportItemRequest(v1.getId(), 3, BigDecimal.valueOf(100000)),
                        new InventoryImportService.ImportItemRequest(v2.getId(), 4, BigDecimal.valueOf(150000))
                )
        );

        mockMvc.perform(post("/api/inventory-imports")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", reqId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validImport)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalCost").value(900000));

        assertThat(readSalespointStock(v1)).isEqualTo(initial1 + 3);
        assertThat(readSalespointStock(v2)).isEqualTo(initial2 + 4);
        assertThat(inventoryService.getVariantInventory(v1.getId()).getStock()).isEqualTo(initial1 + 3);

        // Idempotency: re-sending same requestId must return 409 and NOT add stock again
        mockMvc.perform(post("/api/inventory-imports")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Idempotency-Key", reqId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validImport)))
                .andExpect(status().isConflict());

        assertThat(readSalespointStock(v1)).isEqualTo(initial1 + 3);

        // Invalid second line (non-existent variantId) -> entire transaction rolls back!
        var failingImport = new InventoryImportService.ImportRequest(
                "Sport Supplier",
                "Should rollback",
                "REQ-FAIL-" + System.nanoTime(),
                List.of(
                        new InventoryImportService.ImportItemRequest(v1.getId(), 10, BigDecimal.valueOf(100000)),
                        new InventoryImportService.ImportItemRequest(9999999L, 2, BigDecimal.valueOf(50000))
                )
        );

        mockMvc.perform(post("/api/inventory-imports")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failingImport)))
                .andExpect(status().isNotFound());

        // Stock of v1 in Salespoint UniqueInventory must remain unchanged after rollback
        assertThat(readSalespointStock(v1)).isEqualTo(initial1 + 3);
    }

    @Test
    void concurrentStockUpdates_inSalespointInventory_preserveExactTotal() throws Exception {
        ProductVariant target = variantRepository.findAll().get(0);
        int startStock = readSalespointStock(target);

        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> inventoryService.addStock(target.getId(), 5, "CONCURRENT_TEST").getStock());
        }

        List<Future<Integer>> futures = pool.invokeAll(tasks);
        for (Future<Integer> f : futures) {
            f.get();
        }
        pool.shutdown();

        int finalStock = readSalespointStock(target);
        assertThat(finalStock).isEqualTo(startStock + threads * 5);
    }

    @Test
    void createAndLockStaffUser_andEnforceRbac() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());

        // Seller accessing Admin endpoint -> 403
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());

        // Admin creates new seller account
        String username = "staff_" + System.nanoTime();
        String createBody = """
                { "username": "%s", "email": "%s@test.local", "fullName": "Staff Test", "password": "password123", "role": "ROLE_SELLER" }
                """.formatted(username, username);

        MvcResult createdRes = mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        long userId = objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("id").asLong();

        // Lock the account
        mockMvc.perform(patch("/api/admin/users/" + userId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        assertThat(jdbcTemplate.queryForMap("SELECT is_active, enabled FROM users WHERE id = ?", userId))
                .containsEntry("IS_ACTIVE", false)
                .containsEntry("ENABLED", false);

        // Locked user cannot log in -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(username, "password123"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/admin/users/" + userId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
        assertThat(jdbcTemplate.queryForMap("SELECT is_active, enabled FROM users WHERE id = ?", userId))
                .containsEntry("IS_ACTIVE", true)
                .containsEntry("ENABLED", true);
    }

    @Test
    void adminInventoryAndReportEndpointsRequireAdminAndReturnReportData() throws Exception {
        long orderId = System.nanoTime() & Long.MAX_VALUE;
        java.sql.Timestamp createdAt = java.sql.Timestamp.from(java.time.Instant.now());
        long soldVariantId = variantRepository.findAll().get(0).getId();
        long adminId = userRepository.findByUsername("admin").orElseThrow().getId();
        jdbcTemplate.update("INSERT INTO orders (id, status, channel, total_amount, created_at) VALUES (?, ?, ?, ?, ?)",
                orderId, "COMPLETED", "ONLINE", BigDecimal.valueOf(200), createdAt);
        jdbcTemplate.update("INSERT INTO orders (id, status, channel, total_amount, created_at) VALUES (?, ?, ?, ?, ?)",
                orderId + 1, "COMPLETED", "POS", BigDecimal.valueOf(300), createdAt);
        jdbcTemplate.update("INSERT INTO orders (id, status, channel, total_amount, created_at) VALUES (?, ?, ?, ?, ?)",
                orderId + 2, "CONFIRMED", "ONLINE", BigDecimal.valueOf(900), createdAt);
        jdbcTemplate.update("INSERT INTO order_items (order_id, variant_id, product_name_snapshot, quantity, line_total) VALUES (?, ?, ?, ?, ?)",
                orderId, soldVariantId, "Snapshot item", 2, BigDecimal.valueOf(200));
        jdbcTemplate.update("INSERT INTO order_items (order_id, variant_id, product_name_snapshot, quantity, line_total) VALUES (?, ?, ?, ?, ?)",
                orderId + 1, soldVariantId, "Snapshot item", 1, BigDecimal.valueOf(150));
        jdbcTemplate.update("INSERT INTO order_items (order_id, variant_id, product_name_snapshot, quantity, line_total) VALUES (?, ?, ?, ?, ?)",
                orderId + 2, 7002, "Uncompleted item", 20, BigDecimal.valueOf(900));
        jdbcTemplate.update("""
                INSERT INTO inventory_imports
                    (import_code, supplier_name, supplier, created_by, total_cost, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, "REPORT-" + orderId, "Report supplier", "Report supplier", adminId,
                BigDecimal.valueOf(125), createdAt);
        java.time.LocalDate currentMonthStart = java.time.LocalDate.now().withDayOfMonth(1);
        java.time.LocalDate currentMonthEnd = java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.lastDayOfMonth());
        BigDecimal expectedPurchaseCost = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(total_cost), 0) FROM inventory_imports WHERE DATE(created_at) >= ? AND DATE(created_at) <= ?",
                BigDecimal.class,
                java.sql.Date.valueOf(currentMonthStart),
                java.sql.Date.valueOf(currentMonthEnd));

        mockMvc.perform(get("/api/admin/inventory/low-stock")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").value(500))
                .andExpect(jsonPath("$.orderCount").value(2))
                .andExpect(jsonPath("$.revenueByChannel.online").isNumber())
                .andExpect(jsonPath("$.revenueByChannel.online").value(200))
                .andExpect(jsonPath("$.revenueByChannel.pos").isNumber())
                .andExpect(jsonPath("$.revenueByChannel.pos").value(300))
                .andExpect(jsonPath("$.purchaseCost").value(expectedPurchaseCost.doubleValue()))
                .andExpect(jsonPath("$.profit").value(500 - expectedPurchaseCost.doubleValue()))
                .andExpect(jsonPath("$.chart.length()").value(3))
                .andExpect(jsonPath("$.chart[0].from").value(currentMonthStart.toString()))
                .andExpect(jsonPath("$.chart[0].to").value(currentMonthStart.withDayOfMonth(10).toString()))
                .andExpect(jsonPath("$.chart[1].from").value(currentMonthStart.withDayOfMonth(11).toString()))
                .andExpect(jsonPath("$.chart[1].to").value(currentMonthStart.withDayOfMonth(20).toString()))
                .andExpect(jsonPath("$.chart[2].from").value(currentMonthStart.withDayOfMonth(21).toString()))
                .andExpect(jsonPath("$.chart[2].to").value(currentMonthEnd.toString()))
                .andExpect(jsonPath("$.topProducts").isArray())
                .andExpect(jsonPath("$.topProducts[0].variantId").value(soldVariantId))
                .andExpect(jsonPath("$.topProducts[0].quantitySold").value(3))
                .andExpect(jsonPath("$.topProducts[0].revenue").value(350));

        mockMvc.perform(get("/api/admin/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("period", "CUSTOM")
                        .param("from", "2026-12-31")
                        .param("to", "2026-12-01"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("sort", "best_selling")
                        .param("period", "MONTH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantitySold").value(3));

        mockMvc.perform(get("/api/admin/inventory/low-stock")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private record LoginPayload(String username, String password) {}
}
