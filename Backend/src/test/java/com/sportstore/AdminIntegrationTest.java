package com.sportstore;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import org.salespointframework.catalog.Product.ProductIdentifier;
import org.salespointframework.inventory.UniqueInventory;
import org.salespointframework.inventory.UniqueInventoryItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mock.web.MockHttpSession;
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
    private UniqueInventory<UniqueInventoryItem> salespointInventory;

    @Autowired
    private SportCatalog sportCatalog;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
            createTestAccount("admin", "ROLE_ADMIN");
            createTestAccount("seller", "ROLE_SELLER");
            createTestSport("Chạy bộ");
            createTestSport("Gym");
            prepareReportTables();
            adminToken = loginAndGetToken("admin", "123456");
            sellerToken = loginAndGetToken("seller", "123456");
            secondSellerToken = loginAndGetToken("seller2", "123456");
            customerToken = loginAndGetToken("buyer", "123456");
            seedInventoryVariants();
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
        if (variantRepository.findAll().stream()
                .anyMatch(variant -> "Fixture".equals(variant.getProduct().getBrand()))) return;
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

    private ProductVariant findFixtureVariant(String size) {
        return variantRepository.findAll().stream()
                .filter(variant -> "Fixture".equals(variant.getProduct().getBrand()))
                .filter(variant -> size.equals(variant.getSizeLabel()))
                .findFirst()
                .orElseThrow();
    }

    private void prepareReportTables() {
        jdbcTemplate.execute("ALTER TABLE inventory_import_items ALTER COLUMN subtotal SET DEFAULT 0");
        jdbcTemplate.execute("ALTER TABLE order_items ADD COLUMN IF NOT EXISTS line_total DECIMAL(15, 2) DEFAULT 0");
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

    private Customer createTestCustomer(String name) {
        Customer customer = new Customer();
        customer.setFullName(name);
        customer.setPhone("09" + Math.abs(System.nanoTime() % 1_000_000_000L));
        customer.setTier("STANDARD");
        customer.setTotalSpent(BigDecimal.ZERO);
        return customerRepository.saveAndFlush(customer);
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

    private int readStock(ProductVariant variant) {
        return inventoryService.getStock(variant.getId());
    }

    private int readSalespointStock(ProductVariant variant) {
        return salespointInventory.findByProductIdentifier(
                        ProductIdentifier.of(variant.getSalespointProductId()))
                .orElseThrow()
                .getQuantity()
                .getAmount()
                .intValueExact();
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

    @Test
    void buyerSessionCartCheckoutAndSellerConfirmationShareTheSameOrder() throws Exception {
        ProductVariant ordered = findFixtureVariant("40");
        ProductVariant unselected = findFixtureVariant("41");
        inventoryService.setAbsoluteStock(ordered.getId(), 10, "BUYER_TEST");
        inventoryService.setAbsoluteStock(unselected.getId(), 10, "BUYER_TEST");
        mockMvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());

        var loginToken = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) loginToken.getRequest().getSession(false);
        JsonNode csrf = objectMapper.readTree(loginToken.getResponse().getContentAsString());
        String login = objectMapper.writeValueAsString(new LoginPayload("buyer", "123456"));
        mockMvc.perform(post("/api/auth/login").session(session).header("X-Auth-Mode", "session")
                        .contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isForbidden());
        var signedIn = mockMvc.perform(post("/api/auth/login").session(session).header("X-Auth-Mode", "session")
                        .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                        .contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ROLE_CUSTOMER")).andReturn();
        session = (MockHttpSession) signedIn.getRequest().getSession(false);
        mockMvc.perform(get("/api/cart").session(session).header("X-Expected-Account", "another-buyer"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/cart").session(session).header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/cart").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());

        csrf = objectMapper.readTree(mockMvc.perform(get("/api/auth/csrf").session(session))
                .andReturn().getResponse().getContentAsString());
        String header = csrf.get("headerName").asText();
        String token = csrf.get("token").asText();
        mockMvc.perform(post("/api/cart/items").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variantId\":" + ordered.getId() + ",\"quantity\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].quantity").value(2));
        var cart = mockMvc.perform(post("/api/cart/items").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variantId\":" + unselected.getId() + ",\"quantity\":1}"))
                .andExpect(status().isOk()).andReturn();
        long uncheckedId = objectMapper.readTree(cart.getResponse().getContentAsString()).get("items").get(1).get("id").asLong();
        mockMvc.perform(patch("/api/cart/items/" + uncheckedId).session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"selected\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[1].selected").value(false));

        String checkout = """
                {"requestId":"%s","recipientName":"Buyer","recipientPhone":"0990990123",
                 "shippingAddress":"Demo","note":"Gọi trước","paymentMethod":"COD",
                 "items":[{"variantId":%d,"quantity":2}]}
                """.formatted(UUID.randomUUID(), ordered.getId());
        var placed = mockMvc.perform(post("/api/orders").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON).content(checkout))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.paymentMethod").value("COD"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID")).andReturn();
        long orderId = objectMapper.readTree(placed.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/orders").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON).content(checkout))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(orderId));
        mockMvc.perform(get("/api/cart").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].id").value(uncheckedId))
                .andExpect(jsonPath("$.items[0].selected").value(false));
        assertThat(inventoryService.getStock(ordered.getId())).isEqualTo(8);

        mockMvc.perform(post("/api/orders/" + orderId + "/confirm").header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mockMvc.perform(get("/api/orders/" + orderId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertThat(inventoryService.getStock(ordered.getId())).isEqualTo(8);

        String onlineCheckout = checkout.replace("COD", "TRANSFER")
                .replace(objectMapper.readTree(checkout).path("requestId").asText(), UUID.randomUUID().toString());
        long countBeforePayment = orderRepository.count();
        mockMvc.perform(post("/api/orders").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON).content(onlineCheckout))
                .andExpect(status().isBadRequest());
        var startedPayment = mockMvc.perform(post("/api/payments/sepay/checkouts").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"order\":" + onlineCheckout + ",\"paymentMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("UNPAID")).andReturn();
        var payment = objectMapper.readTree(startedPayment.getResponse().getContentAsString());
        String invoice = payment.path("checkoutId").asText();
        String amount = payment.path("checkout").path("fields").path("order_amount").asText();

        mockMvc.perform(get("/api/payments/sepay/return").param("invoice", invoice).param("result", "cancel"))
                .andExpect(status().isSeeOther());
        assertThat(orderRepository.count()).isEqualTo(countBeforePayment);
        assertThat(inventoryService.getStock(ordered.getId())).isEqualTo(8);

        String ipn = """
                {"notification_type":"ORDER_PAID",
                  "order":{"order_invoice_number":"%s","order_amount":"%s","order_currency":"VND","order_status":"CAPTURED"},
                  "transaction":{"id":"fixture-%s","transaction_type":"PAYMENT","transaction_status":"APPROVED",
                                 "transaction_amount":"%s","transaction_currency":"VND"}}
                """.formatted(invoice, amount, invoice, amount);
        mockMvc.perform(post("/api/payments/sepay/ipn").contentType(MediaType.APPLICATION_JSON).content(ipn))
                .andExpect(status().isUnauthorized());
        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/payments/sepay/ipn").header("X-Secret-Key", "local-test-ipn-key")
                            .contentType(MediaType.APPLICATION_JSON).content(ipn))
                    .andExpect(status().isOk());
        }
        assertThat(orderRepository.count()).isEqualTo(countBeforePayment + 1);
        assertThat(inventoryService.getStock(ordered.getId())).isEqualTo(6);
        mockMvc.perform(post("/api/payments/sepay/checkouts/" + invoice + "/check").session(session).header(header, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.orderId").isNumber());
    }

    @Test
    void createValidProduct_integratesSalespointCatalogAndInventory_andPreservesVariantIdsOnUpdate() throws Exception {
        String payload = """
                {
                  "name": "Giày Test Pro",
                  "type": "EQUIPMENT",
                  "sport": "Running",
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

        String sku1 = responseVariant1.getSku();
        String sku2 = responseVariant2.getSku();
        assertThat(sku1).matches("SP\\d{3,}-40");
        assertThat(sku2).matches("SP\\d{3,}-41");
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
        assertThat(readSalespointStock(v1)).isEqualTo(10);
        assertThat(readSalespointStock(v2)).isEqualTo(5);

        // Update product while preserving variant IDs and syncing inventory.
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
        assertThat(sportCatalog.findBySkuIgnoreCase(sku1).orElseThrow().getName())
                .contains("Giày Test Pro V2");
        assertThat(readStock(updated.getVariants().get(0))).isEqualTo(15);
        assertThat(readSalespointStock(variantRepository.findById(variant1Id).orElseThrow())).isEqualTo(15);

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
    void inventoryUpdateRepairsMissingSalespointInventoryProjection() {
        ProductVariant variant = variantRepository.findBySkuIgnoreCase("SP05-STD").orElseGet(() -> {
            ProductVariant fixture = findFixtureVariant("40");
            fixture.setSku("SP05-STD");
            return variantRepository.saveAndFlush(fixture);
        });
        int canonicalStock = inventoryService.getStock(variant.getId());
        salespointInventory.findByProductIdentifier(ProductIdentifier.of(variant.getSalespointProductId()))
                .ifPresent(salespointInventory::delete);

        inventoryService.setAbsoluteStock(variant.getId(), canonicalStock, "REPAIR_SALESPOINT_PROJECTION_TEST");

        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(canonicalStock);
        assertThat(readSalespointStock(variant)).isEqualTo(canonicalStock);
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
        assertThat(readStock(existing)).isEqualTo(5);
    }

    @Test
    void generateUniqueSkuAndRejectNegativePriceOrStock() throws Exception {
        String sku = "DUP-SKU-" + System.nanoTime();
        String validPayload = """
                {
                  "name": "Test SKU shirt",
                  "type": "CLOTHING",
                  "sport": "Gym",
                  "brand": "Flex",
                  "basePrice": 200000,
                  "variants": [
                    { "sku": "%s", "sizeLabel": "M", "priceOverride": 200000, "stock": 5 }
                  ]
                }
                """.formatted(sku);

        MvcResult firstProduct = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isCreated())
                .andReturn();
        String firstGeneratedSku = objectMapper.readTree(firstProduct.getResponse().getContentAsString())
                .path("variants").get(0).path("sku").asText();

        MvcResult secondProduct = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isCreated())
                .andReturn();
        String secondGeneratedSku = objectMapper.readTree(secondProduct.getResponse().getContentAsString())
                .path("variants").get(0).path("sku").asText();
        assertThat(firstGeneratedSku).isNotEqualTo(sku);
        assertThat(secondGeneratedSku).isNotEqualTo(firstGeneratedSku);

        String negativePricePayload = """
                { "name": "Negative price", "basePrice": -100, "variants": [] }
                """;
        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(negativePricePayload))
                .andExpect(status().isBadRequest());

        ProductVariant existing = variantRepository.findBySku(firstGeneratedSku).orElseThrow();
        mockMvc.perform(put("/api/inventory/" + existing.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .param("stock", "-1"))
                .andExpect(status().isBadRequest());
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
                        .header("Idempotency-Key", reqId)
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
                        .header("Idempotency-Key", reqId)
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
        ProductVariant variant = findFixtureVariant("40");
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
                .andExpect(jsonPath("$.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.paymentConfirmedAt").isNotEmpty())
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
    void sellerPosTransferRemainsUnpaidUntilVerifiedSePayNotification() throws Exception {
        ProductVariant variant = findFixtureVariant("40");
        Customer customer = createTestCustomer("POS Transfer Customer");
        int initialStock = inventoryService.getStock(variant.getId());
        String payload = """
                { "customerId": %d, "items": [{ "variantId": %d, "quantity": 1 }],
                  "discountAmount": 0, "paymentMethod": "TRANSFER", "paymentConfirmed": true }
                """.formatted(customer.getId(), variant.getId());
        var created = mockMvc.perform(post("/api/orders/pos")
                        .header("Authorization", "Bearer " + sellerToken)
                        .header("Idempotency-Key", "pos-transfer-" + System.nanoTime())
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.paymentConfirmedAt").doesNotExist())
                .andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 1);

        mockMvc.perform(post("/api/seller/orders/" + orderId + "/collect-cod")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isConflict());

        var started = mockMvc.perform(post("/api/seller/orders/" + orderId + "/payments/sepay")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"BANK_TRANSFER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.checkout.url").value("https://pay-sandbox.sepay.vn/v1/checkout/init"))
                .andReturn();
        JsonNode checkout = objectMapper.readTree(started.getResponse().getContentAsString()).path("checkout").path("fields");
        String invoice = checkout.path("order_invoice_number").asText();
        String amount = checkout.path("order_amount").asText();
        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isConflict());
        var returned = mockMvc.perform(get("/api/payments/sepay/return")
                        .param("invoice", invoice).param("result", "success"))
                .andExpect(status().isSeeOther()).andReturn();
        assertThat(returned.getResponse().getRedirectedUrl())
                .contains("/seller/orders").contains("sepayOrder=" + orderId);
        String ipn = """
                {"notification_type":"ORDER_PAID",
                  "order":{"order_invoice_number":"%s","order_amount":"%s","order_currency":"VND","order_status":"CAPTURED"},
                  "transaction":{"id":"pos-fixture-%s","transaction_type":"PAYMENT","transaction_status":"APPROVED",
                                 "transaction_amount":"%s","transaction_currency":"VND"}}
                """.formatted(invoice, amount, invoice, amount);
        mockMvc.perform(post("/api/payments/sepay/ipn").header("X-Secret-Key", "local-test-ipn-key")
                        .contentType(MediaType.APPLICATION_JSON).content(ipn))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/payments/sepay/ipn").header("X-Secret-Key", "local-test-ipn-key")
                        .contentType(MediaType.APPLICATION_JSON).content(ipn))
                .andExpect(status().isOk());

        StoreOrder paid = orderRepository.findById(orderId).orElseThrow();
        assertThat(paid.paymentStatus()).isEqualTo(com.sportstore.order.OrderPaymentStatus.PAID);
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(paid.getPaymentConfirmedBy()).isNull();
        assertThat(paid.getPaymentConfirmedAt()).isNotNull();
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 1);
        assertThat(customerRepository.findById(customer.getId()).orElseThrow().getTotalSpent())
                .isEqualByComparingTo(BigDecimal.valueOf(1000));
        mockMvc.perform(get("/api/seller/orders/" + orderId)
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));
        mockMvc.perform(post("/api/seller/orders/" + orderId + "/payments/sepay/check")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));
    }

    @Test
    void sellerCanCancelUnpaidPosTransferBeforeGatewayStartAndRestoreStock() throws Exception {
        ProductVariant variant = findFixtureVariant("40");
        int initialStock = inventoryService.getStock(variant.getId());
        String payload = """
                { "customerId": null, "items": [{ "variantId": %d, "quantity": 2 }],
                  "discountAmount": 0, "paymentMethod": "TRANSFER", "paymentConfirmed": false }
                """.formatted(variant.getId());
        var created = mockMvc.perform(post("/api/orders/pos")
                        .header("Authorization", "Bearer " + sellerToken)
                        .header("Idempotency-Key", "pos-transfer-cancel-" + System.nanoTime())
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andReturn();
        long orderId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock);
    }

    @Test
    void sellerOnlineOrderActions_deductRestoreAndRejectStockOnce() throws Exception {
        ProductVariant variant = findFixtureVariant("40");
        int initialStock = inventoryService.getStock(variant.getId());
        StoreOrder order = createPendingOnlineOrder(variant, 2);

        mockMvc.perform(post("/api/orders/" + order.getId() + "/confirm")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertThat(inventoryService.getStock(variant.getId())).isEqualTo(initialStock - 2);

        mockMvc.perform(post("/api/orders/" + order.getId() + "/complete")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/seller/orders/" + order.getId() + "/collect-cod")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID"))
                .andExpect(jsonPath("$.paymentConfirmedBy")
                        .value(userRepository.findByUsername("seller").orElseThrow().getId()))
                .andExpect(jsonPath("$.paymentConfirmedAt").isNotEmpty());
        mockMvc.perform(post("/api/seller/orders/" + order.getId() + "/collect-cod")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isConflict());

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
        ProductVariant variant = findFixtureVariant("40");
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
        ProductVariant variant = findFixtureVariant("40");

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
        ProductVariant variant = findFixtureVariant("40");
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
        mockMvc.perform(post("/api/seller/orders/" + confirmedForSellerB.getId() + "/collect-cod")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/seller/orders/" + confirmedForSellerB.getId() + "/payments/sepay")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/seller/orders/" + confirmedForSellerB.getId() + "/payments/sepay/check")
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
        ProductVariant variant = findFixtureVariant("40");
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
        java.time.LocalDate reportDate = java.time.LocalDate.of(2001, 4, 15);
        java.sql.Timestamp createdAt = java.sql.Timestamp.valueOf(reportDate.atStartOfDay());
        long soldVariantId = variantRepository.findAll().get(0).getId();
        long adminId = userRepository.findByUsername("admin").orElseThrow().getId();
        String insertOrder = """
                INSERT INTO orders
                    (id, order_code, channel, recipient_name, recipient_phone, payment_method, status,
                     subtotal_amount, discount_amount, total_amount, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(insertOrder, orderId, "REPORT-" + orderId, "ONLINE", "Report customer", "09000000000",
                "COD", "COMPLETED", BigDecimal.valueOf(200), BigDecimal.ZERO, BigDecimal.valueOf(200), createdAt, createdAt);
        jdbcTemplate.update(insertOrder, orderId + 1, "REPORT-" + (orderId + 1), "POS", "Report customer", "09000000000",
                "CASH", "COMPLETED", BigDecimal.valueOf(300), BigDecimal.ZERO, BigDecimal.valueOf(300), createdAt, createdAt);
        jdbcTemplate.update(insertOrder, orderId + 2, "REPORT-" + (orderId + 2), "ONLINE", "Report customer", "09000000000",
                "COD", "CONFIRMED", BigDecimal.valueOf(900), BigDecimal.ZERO, BigDecimal.valueOf(900), createdAt, createdAt);
        String insertOrderItem = """
                INSERT INTO order_items
                    (order_id, variant_id, product_name_snapshot, size_label_snapshot, quantity, unit_price, line_total)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(insertOrderItem, orderId, soldVariantId, "Snapshot item", "M", 2,
                BigDecimal.valueOf(100), BigDecimal.valueOf(200));
        jdbcTemplate.update(insertOrderItem, orderId + 1, soldVariantId, "Snapshot item", "M", 1,
                BigDecimal.valueOf(150), BigDecimal.valueOf(150));
        jdbcTemplate.update(insertOrderItem, orderId + 2, 7002, "Uncompleted item", "M", 20,
                BigDecimal.valueOf(45), BigDecimal.valueOf(900));
        jdbcTemplate.update("""
                INSERT INTO inventory_imports
                    (import_code, supplier_name, supplier, created_by, total_cost, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, "REPORT-" + orderId, "Report supplier", "Report supplier", adminId,
                BigDecimal.valueOf(125), createdAt);
        BigDecimal expectedPurchaseCost = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(total_cost), 0) FROM inventory_imports WHERE DATE(created_at) = ?",
                BigDecimal.class,
                java.sql.Date.valueOf(reportDate));

        mockMvc.perform(get("/api/admin/inventory/low-stock")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("period", "CUSTOM")
                        .param("from", reportDate.toString())
                        .param("to", reportDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").value(500))
                .andExpect(jsonPath("$.orderCount").value(2))
                .andExpect(jsonPath("$.revenueByChannel.online").isNumber())
                .andExpect(jsonPath("$.revenueByChannel.online").value(200))
                .andExpect(jsonPath("$.revenueByChannel.pos").isNumber())
                .andExpect(jsonPath("$.revenueByChannel.pos").value(300))
                .andExpect(jsonPath("$.purchaseCost").value(expectedPurchaseCost.doubleValue()))
                .andExpect(jsonPath("$.profit").value(500 - expectedPurchaseCost.doubleValue()))
                .andExpect(jsonPath("$.chart.length()").value(1))
                .andExpect(jsonPath("$.chart[0].from").value(reportDate.toString()))
                .andExpect(jsonPath("$.chart[0].to").value(reportDate.toString()))
                .andExpect(jsonPath("$.topProducts").isArray())
                .andExpect(jsonPath("$.topProducts[0].variantId").value(soldVariantId))
                .andExpect(jsonPath("$.topProducts[0].quantitySold").value(3))
                .andExpect(jsonPath("$.topProducts[0].revenue").value(350));

        java.time.LocalDate currentMonthStart = java.time.LocalDate.now().withDayOfMonth(1);
        java.time.LocalDate currentMonthEnd = java.time.LocalDate.now()
                .with(java.time.temporal.TemporalAdjusters.lastDayOfMonth());
        mockMvc.perform(get("/api/admin/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("period", "MONTH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chart.length()").value(3))
                .andExpect(jsonPath("$.chart[0].from").value(currentMonthStart.toString()))
                .andExpect(jsonPath("$.chart[0].to").value(currentMonthStart.withDayOfMonth(10).toString()))
                .andExpect(jsonPath("$.chart[1].from").value(currentMonthStart.withDayOfMonth(11).toString()))
                .andExpect(jsonPath("$.chart[1].to").value(currentMonthStart.withDayOfMonth(20).toString()))
                .andExpect(jsonPath("$.chart[2].from").value(currentMonthStart.withDayOfMonth(21).toString()))
                .andExpect(jsonPath("$.chart[2].to").value(currentMonthEnd.toString()));

        mockMvc.perform(get("/api/admin/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("period", "CUSTOM")
                        .param("from", "2026-12-31")
                        .param("to", "2026-12-01"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("sort", "best_selling")
                        .param("period", "CUSTOM")
                        .param("from", reportDate.toString())
                        .param("to", reportDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantitySold").value(3));

        mockMvc.perform(get("/api/admin/inventory/low-stock")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private record LoginPayload(String username, String password) {}
}
