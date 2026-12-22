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
import com.sportstore.catalog.SportProduct;
import com.sportstore.config.ApiException;
import com.sportstore.inventory.InventoryImportService;
import com.sportstore.inventory.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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

    private String adminToken;
    private String sellerToken;

    @BeforeEach
    void setupTokens() throws Exception {
        if (adminToken == null) {
            adminToken = loginAndGetToken("admin", "123456");
            sellerToken = loginAndGetToken("seller", "123456");
        }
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
        String sku1 = "TEST-RUN-" + System.nanoTime() + "-40";
        String sku2 = "TEST-RUN-" + System.nanoTime() + "-41";
        String payload = """
                {
                  "name": "Giày Test Pro",
                  "type": "Giày",
                  "sport": "Chạy bộ",
                  "brand": "SportX",
                  "basePrice": 500000,
                  "variants": [
                    { "sku": "%s", "sizeLabel": "40", "priceOverride": 500000, "stock": 10 },
                    { "sku": "%s", "sizeLabel": "41", "priceOverride": 520000, "stock": 5 }
                  ]
                }
                """.formatted(sku1, sku2);

        MvcResult createRes = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.variants.length()").value(2))
                .andReturn();

        SportProduct created = objectMapper.readValue(createRes.getResponse().getContentAsString(), SportProduct.class);
        ProductVariant v1 = created.getVariants().get(0);
        ProductVariant v2 = created.getVariants().get(1);
        Long variant1Id = v1.getId();
        Long variant2Id = v2.getId();

        // Verify Salespoint Catalog & UniqueInventory entries were created
        SportCatalogItem spItem1 = sportCatalog.findBySkuIgnoreCase(sku1).orElseThrow();
        assertThat(spItem1.getName()).contains("Giày Test Pro");
        assertThat(spItem1.getCategories().toList()).contains("Giày", "Chạy bộ", "SportX");
        assertThat(readSalespointStock(v1)).isEqualTo(10);
        assertThat(readSalespointStock(v2)).isEqualTo(5);

        // Update product preserving variant IDs and syncing Salespoint Catalog + UniqueInventory
        created.setName("Giày Test Pro V2");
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
        assertThat(readSalespointStock(updated.getVariants().get(0))).isEqualTo(15);

        // Deactivate product (DELETE -> active=false -> 204, then GET -> 404)
        mockMvc.perform(delete("/api/products/" + created.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/" + created.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectDuplicateSku_negativePrice_andNegativeStock() throws Exception {
        String sku = "DUP-SKU-" + System.nanoTime();
        String validPayload = """
                {
                  "name": "Áo Test SKU",
                  "type": "Áo",
                  "sport": "Gym",
                  "brand": "Flex",
                  "basePrice": 200000,
                  "variants": [
                    { "sku": "%s", "sizeLabel": "M", "priceOverride": 200000, "stock": 5 }
                  ]
                }
                """.formatted(sku);

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isCreated());

        // Duplicate SKU -> 409
        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isConflict());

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
        ProductVariant existing = variantRepository.findBySku(sku).orElseThrow();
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
                { "username": "%s", "password": "password123", "role": "ROLE_SELLER" }
                """.formatted(username);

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

        // Locked user cannot log in -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(username, "password123"))))
                .andExpect(status().isUnauthorized());
    }

    private record LoginPayload(String username, String password) {}
}
