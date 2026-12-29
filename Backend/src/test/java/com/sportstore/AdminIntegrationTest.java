package com.sportstore;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
import com.sportstore.catalog.CatalogService;
import com.sportstore.catalog.Sport;
import com.sportstore.catalog.SportCatalog;
import com.sportstore.catalog.SportCatalogItem;
import com.sportstore.catalog.SportRepository;
import com.sportstore.catalog.SportProduct;
import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.config.ApiException;
import com.sportstore.inventory.InventoryImportService;
import com.sportstore.inventory.InventoryService;
import com.sportstore.order.OrderChannel;
import com.sportstore.order.OrderRepository;
import com.sportstore.order.OrderStatus;
import com.sportstore.order.PaymentMethod;
import com.sportstore.order.StoreOrder;
import com.sportstore.order.StoreOrderItem;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
    private SportRepository sportRepository;

    @Autowired
    private CatalogService catalogService;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private SportCatalog sportCatalog;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CustomerRepository customerRepository;

    private String adminToken;
    private String sellerToken;
    private String secondSellerToken;
    private String customerToken;

    @BeforeEach
    void setupTokens() throws Exception {
        ensureSport("Running");
        ensureSport("Gym");
        ensureTestUser("admin", "ROLE_ADMIN", "admin@integration.test", "Test Admin");
        ensureTestUser("seller", "ROLE_SELLER", "seller@integration.test", "Test Seller");
        ensureTestUser("seller2", "ROLE_SELLER", "seller2@integration.test", "Test Seller Two");
        ensureTestUser("buyer", "ROLE_CUSTOMER", "buyer@integration.test", "Test Buyer");
        ensureBaseProduct();
        if (adminToken == null) {
            adminToken = loginAndGetToken("admin", "123456");
            sellerToken = loginAndGetToken("seller", "123456");
            secondSellerToken = loginAndGetToken("seller2", "123456");
            customerToken = loginAndGetToken("buyer", "123456");
        }
    }

    private void ensureSport(String name) {
        if (sportRepository.findByNameIgnoreCase(name).isEmpty()) {
            Sport sport = new Sport();
            sport.setName(name);
            sportRepository.save(sport);
        }
    }

    private void ensureTestUser(String username, String role, String email, String fullName) {
        if (userRepository.findByUsername(username).isPresent()) return;
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode("123456"));
        user.setRole(role);
        user.setEnabled(true);
        userRepository.save(user);
    }

    private void ensureBaseProduct() {
        if (variantRepository.count() >= 2) return;
        SportProduct product = new SportProduct();
        product.setName("Integration fixture shoes");
        product.setType("EQUIPMENT");
        product.setSport("Running");
        product.setBrand("Fixture");
        product.setBasePrice(BigDecimal.valueOf(1000));
        product.setVariants(new ArrayList<>(List.of(
                fixtureVariant("FIXTURE-RUN-40", "40"),
                fixtureVariant("FIXTURE-RUN-41", "41"))));
        catalogService.createProduct(product);
    }

    private ProductVariant fixtureVariant(String sku, String size) {
        ProductVariant variant = new ProductVariant();
        variant.setSku(sku);
        variant.setSizeLabel(size);
        variant.setPriceOverride(BigDecimal.valueOf(1000));
        variant.setStock(20);
        return variant;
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

    private int readStock(ProductVariant variant) {
        return inventoryService.getStock(variant.getId());
    }

    private StoreOrder createPendingOnlineOrder(ProductVariant variant, int quantity) {
        LocalDateTime now = LocalDateTime.now();
        StoreOrder order = new StoreOrder();
        order.setOrderCode("ONLINE-TEST-" + System.nanoTime());
        order.setChannel(OrderChannel.ONLINE);
        order.setRecipientName("Online Test Customer");
        order.setRecipientPhone("09000000000");
        order.setPaymentMethod(PaymentMethod.COD);
        order.setStatus(OrderStatus.PENDING);
        BigDecimal subtotal = BigDecimal.valueOf(1000L * quantity);
        order.setSubtotalAmount(subtotal);
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(subtotal);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        StoreOrderItem item = new StoreOrderItem();
        item.setVariantId(variant.getId());
        item.setProductName(variant.getProductName());
        item.setSizeLabel(variant.getSizeLabel());
        item.setQuantity(quantity);
        item.setUnitPrice(BigDecimal.valueOf(1000));
        order.addItem(item);
        return orderRepository.saveAndFlush(order);
    }

    private Customer createTestCustomer(String name) {
        Customer customer = new Customer();
        customer.setFullName(name);
        customer.setPhone("09" + Math.abs(System.nanoTime() % 1_000_000_000L));
        customer.setTier("STANDARD");
        customer.setTotalSpent(BigDecimal.ZERO);
        return customerRepository.saveAndFlush(customer);
    }

    @Test
    void createValidProduct_integratesSalespointCatalogAndInventory_andPreservesVariantIdsOnUpdate() throws Exception {
        String sku1 = "TEST-RUN-" + System.nanoTime() + "-40";
        String sku2 = "TEST-RUN-" + System.nanoTime() + "-41";
        String payload = """
                {
                  "name": "Giày Test Pro",
                  "type": "EQUIPMENT",
                  "sport": "Running",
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

        // Verify that the canonical variant is projected to Salespoint's Product/Catalog.
        SportCatalogItem salespointItem = sportCatalog.findBySkuIgnoreCase(sku1).orElseThrow();
        assertThat(salespointItem.getName()).contains("Giày Test Pro");
        assertThat(salespointItem.getCategories().toList()).contains("EQUIPMENT", "Running", "SportX");
        assertThat(salespointItem.getPrice().getNumber().numberValue(BigDecimal.class))
                .isEqualByComparingTo(BigDecimal.valueOf(500000));
        assertThat(variantRepository.findBySku(sku1).orElseThrow().getSalespointProductId())
                .isEqualTo(salespointItem.getId().toString());
        assertThat(readStock(v1)).isEqualTo(10);
        assertThat(readStock(v2)).isEqualTo(5);

        // Update product while preserving variant IDs and syncing inventory.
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
        assertThat(sportCatalog.findBySkuIgnoreCase(sku1).orElseThrow().getName())
                .contains("Giày Test Pro V2");
        assertThat(readStock(updated.getVariants().get(0))).isEqualTo(15);

        // Deactivate product (DELETE -> active=false -> 204, then GET -> 404)
        mockMvc.perform(delete("/api/products/" + created.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertThat(sportCatalog.findBySkuIgnoreCase(sku1)).isEmpty();
        assertThat(sportCatalog.findBySkuIgnoreCase(sku2)).isEmpty();

        mockMvc.perform(get("/api/products/" + created.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectDuplicateSku_negativePrice_andNegativeStock() throws Exception {
        String sku = "DUP-SKU-" + System.nanoTime();
        String validPayload = """
                {
                  "name": "Áo Test SKU",
                  "type": "CLOTHING",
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
        assertThat(readStock(existing)).isEqualTo(5);
    }

    @Test
    void importMultipleVariants_updatesInventory_andRollbackOnInvalidLine() throws Exception {
        List<ProductVariant> all = variantRepository.findAll();
        assertThat(all.size()).isGreaterThanOrEqualTo(2);
        ProductVariant v1 = all.get(0);
        ProductVariant v2 = all.get(1);
        int initial1 = readStock(v1);
        int initial2 = readStock(v2);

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

        assertThat(readStock(v1)).isEqualTo(initial1 + 3);
        assertThat(readStock(v2)).isEqualTo(initial2 + 4);
        assertThat(inventoryService.getVariantInventory(v1.getId()).getStock()).isEqualTo(initial1 + 3);

        // Idempotency: re-sending same requestId must return 409 and NOT add stock again
        mockMvc.perform(post("/api/inventory-imports")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validImport)))
                .andExpect(status().isConflict());

        assertThat(readStock(v1)).isEqualTo(initial1 + 3);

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
        assertThat(readStock(v1)).isEqualTo(initial1 + 3);
    }

    @Test
    void concurrentStockUpdates_preserveExactTotal() throws Exception {
        ProductVariant target = variantRepository.findAll().get(0);
        int startStock = readStock(target);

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

        int finalStock = readStock(target);
        assertThat(finalStock).isEqualTo(startStock + threads * 5);
    }

    @Test
    void sellerPosCheckout_deductsStockAndIsIdempotent() throws Exception {
        ProductVariant variant = variantRepository.findBySku("FIXTURE-RUN-40").orElseThrow();
        int initialStock = inventoryService.getStock(variant.getId());
        String key = "pos-test-" + System.nanoTime();
        String payload = """
                { "customerId": null, "items": [{ "variantId": %d, "quantity": 2 }],
                  "discountAmount": 0, "paymentMethod": "CASH", "paymentConfirmed": true }
                """.formatted(variant.getId());

        mockMvc.perform(post("/api/orders/pos")
                        .header("Authorization", "Bearer " + sellerToken)
                        .header("Idempotency-Key", key + "-unpaid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload.replace("true", "false")))
                .andExpect(status().is(402));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock);

        mockMvc.perform(post("/api/orders/pos")
                        .header("Authorization", "Bearer " + sellerToken)
                        .header("Idempotency-Key", key + "-insufficient")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload.replace("\"quantity\": 2", "\"quantity\": " + (initialStock + 1))))
                .andExpect(status().isConflict());
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock);

        MvcResult first = mockMvc.perform(post("/api/orders/pos")
                        .header("Authorization", "Bearer " + sellerToken)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.channel").value("POS"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();
        long orderId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/orders/pos")
                        .header("Authorization", "Bearer " + sellerToken)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orderId));

        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);
        mockMvc.perform(get("/api/seller/orders").param("channel", "POS").param("status", "COMPLETED")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + orderId + ")]").isNotEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));
    }

    @Test
    void sellerOnlineOrderActions_deductRestoreAndRejectStockOnce() throws Exception {
        ProductVariant variant = variantRepository.findBySku("FIXTURE-RUN-40").orElseThrow();
        int initialStock = inventoryService.getStock(variant.getId());
        StoreOrder order = createPendingOnlineOrder(variant, 2);

        mockMvc.perform(post("/api/orders/" + order.getId() + "/confirm")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);

        mockMvc.perform(post("/api/orders/" + order.getId() + "/complete")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);

        StoreOrder rejected = createPendingOnlineOrder(variant, 1);
        mockMvc.perform(post("/api/orders/" + rejected.getId() + "/reject")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);

        StoreOrder cancelled = createPendingOnlineOrder(variant, 1);
        mockMvc.perform(post("/api/orders/" + cancelled.getId() + "/confirm")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/orders/" + cancelled.getId() + "/cancel")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);
    }

    @Test
    void twoSellersConfirmingSameOrderOnlyDeductStockOnce() throws Exception {
        ProductVariant variant = variantRepository.findBySku("FIXTURE-RUN-40").orElseThrow();
        int initialStock = inventoryService.getStock(variant.getId());
        StoreOrder order = createPendingOnlineOrder(variant, 2);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> confirmSellerA = () -> mockMvc.perform(post("/api/orders/" + order.getId() + "/confirm")
                        .header("Authorization", "Bearer " + sellerToken))
                .andReturn().getResponse().getStatus();
        Callable<Integer> confirmSellerB = () -> mockMvc.perform(post("/api/orders/" + order.getId() + "/confirm")
                        .header("Authorization", "Bearer " + secondSellerToken))
                .andReturn().getResponse().getStatus();
        List<Future<Integer>> results = pool.invokeAll(List.of(confirmSellerA, confirmSellerB));
        pool.shutdown();

        List<Integer> statuses = List.of(results.get(0).get(), results.get(1).get());
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);
        assertThat(orderRepository.findById(order.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void sellerCanReadProductStockButCannotMutateAdminInventoryOrAccessBuyerProtectedApis() throws Exception {
        ProductVariant variant = variantRepository.findBySku("FIXTURE-RUN-40").orElseThrow();

        mockMvc.perform(get("/api/products").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/inventory").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/inventory/" + variant.getId())
                        .header("Authorization", "Bearer " + sellerToken)
                        .param("stock", "999"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory-imports").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/customers").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void sellerOrderListAndActionsAreRestrictedToUnassignedOrOwnedOrders() throws Exception {
        ProductVariant variant = variantRepository.findBySku("FIXTURE-RUN-40").orElseThrow();
        Long sellerBId = userRepository.findByUsername("seller2").orElseThrow().getId();

        StoreOrder pendingForSellerB = createPendingOnlineOrder(variant, 1);
        pendingForSellerB.setSellerId(sellerBId);
        orderRepository.saveAndFlush(pendingForSellerB);

        StoreOrder unassignedPending = createPendingOnlineOrder(variant, 1);
        mockMvc.perform(get("/api/seller/orders").param("channel", "ONLINE").param("status", "PENDING")
                        .param("page", "0").param("size", "1")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber())
                .andExpect(jsonPath("$.content[?(@.id == " + pendingForSellerB.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$.content[?(@.id == " + unassignedPending.getId() + ")]").isNotEmpty());

        mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/" + pendingForSellerB.getId())
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/orders/" + pendingForSellerB.getId() + "/confirm")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());

        StoreOrder confirmedForSellerB = createPendingOnlineOrder(variant, 1);
        confirmedForSellerB.setSellerId(sellerBId);
        confirmedForSellerB.setStatus(OrderStatus.CONFIRMED);
        orderRepository.saveAndFlush(confirmedForSellerB);
        mockMvc.perform(post("/api/orders/" + confirmedForSellerB.getId() + "/cancel")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/seller/dashboard").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingOrders").isNumber())
                .andExpect(jsonPath("$.posRevenue").isNumber())
                .andExpect(jsonPath("$.onlineRevenue").isNumber())
                .andExpect(jsonPath("$.revenueTrend.length()").value(7))
                .andExpect(jsonPath("$.recentPendingOrders.content").isArray());
    }

    @Test
    void sellerCustomerAndProductSearchUseDatabasePagination() throws Exception {
        ProductVariant variant = variantRepository.findBySku("FIXTURE-RUN-40").orElseThrow();
        Long sellerBId = userRepository.findByUsername("seller2").orElseThrow().getId();
        Customer customerA = createTestCustomer("Seller A Customer");
        Customer customerB = createTestCustomer("Seller B Customer");

        StoreOrder orderA = createPendingOnlineOrder(variant, 1);
        orderA.setCustomerId(customerA.getId());
        orderRepository.saveAndFlush(orderA);
        StoreOrder orderB = createPendingOnlineOrder(variant, 1);
        orderB.setCustomerId(customerB.getId());
        orderB.setSellerId(sellerBId);
        orderB.setStatus(OrderStatus.CONFIRMED);
        orderRepository.saveAndFlush(orderB);

        mockMvc.perform(get("/api/seller/customers").param("q", "Seller A Customer")
                        .param("page", "0").param("size", "1")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Seller A Customer"));
        mockMvc.perform(get("/api/seller/customers").param("q", "Seller B Customer")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/seller/customers/" + customerA.getId() + "/orders")
                        .param("page", "0").param("size", "1")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderA.getId()))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/seller/products").param("page", "0").param("size", "1")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber());
        mockMvc.perform(get("/api/seller/products").param("sku", variant.getSku())
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Integration fixture shoes"));
        mockMvc.perform(get("/api/seller/products").param("size", "51")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isBadRequest());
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
                { "username": "%s", "email": "%s@example.test", "fullName": "Test Staff", "password": "password123", "role": "ROLE_SELLER" }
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

        // Locked user cannot log in -> 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(username, "password123"))))
                .andExpect(status().isUnauthorized());
    }

    private record LoginPayload(String username, String password) {}
}
