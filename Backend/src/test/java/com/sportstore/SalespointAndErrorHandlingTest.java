package com.sportstore;

import java.math.BigDecimal;
import java.util.List;

import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.Sport;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportRepository;
import com.sportstore.inventory.InventoryImport;
import com.sportstore.inventory.InventoryImportService;
import com.sportstore.inventory.InventoryService;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SalespointAndErrorHandlingTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SportRepository sports;

    @Autowired
    private UserAccountRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryImportService importService;

    @Autowired
    private CommandLineRunner repairLegacySalespointData;

    private UserAccount admin;
    private Sport sport;

    @BeforeEach
    void setUp() {
        sport = sports.findByNameIgnoreCase("Bóng đá").orElseGet(() -> {
            Sport s = new Sport();
            s.setName("Bóng đá");
            return sports.save(s);
        });
        admin = users.findByUsername("admin_fix_test").orElseGet(() -> {
            UserAccount u = new UserAccount();
            u.setUsername("admin_fix_test");
            u.setEmail("admin_fix_test@sportstore.local");
            u.setFullName("Admin Fix Test");
            u.setPasswordHash(passwordEncoder.encode("123456"));
            u.setRole("ROLE_ADMIN");
            u.setEnabled(true);
            return users.save(u);
        });
    }

    @Test
    @WithMockUser(username = "admin_fix_test", roles = "ADMIN")
    void newModeImportAddsInitialQuantityToSalespointAndMirrorInventory() {
        InventoryImport receipt = importService.createImport(
                new InventoryImportService.ImportRequest(
                        null,
                        "Test Supplier Co",
                        "Import new product test",
                        "REQ-NEW-" + System.nanoTime(),
                        List.of(new InventoryImportService.ImportItemRequest(
                                null,
                                7,
                                BigDecimal.valueOf(250000),
                                InventoryImportService.ImportMode.NEW,
                                new InventoryImportService.NewProductRequest(
                                        "Giày bóng đá Test New",
                                        "Nike",
                                        sport.getId(),
                                        "SHOES",
                                        BigDecimal.valueOf(250000),
                                        "42",
                                        null,
                                        3,
                                        "https://example.com/shoe.jpg"
                                )
                        ))
                ),
                admin.getId(),
                admin.getUsername(),
                null
        );

        assertThat(receipt.getItems()).hasSize(1);
        Long variantId = receipt.getItems().get(0).getVariantId();
        assertThat(inventoryService.getStock(variantId)).isEqualTo(7);
    }

    @Test
    @WithMockUser(username = "admin_fix_test", roles = "ADMIN")
    void legacySalespointCorruptedRowTriggers500InsteadOf401_andStartupRunnerRepairsCleanly() throws Exception {
        InventoryImport receipt = importService.createImport(
                new InventoryImportService.ImportRequest(
                        null,
                        "Legacy Repair Supplier",
                        "Seed owned product",
                        "REQ-REPAIR-" + System.nanoTime(),
                        List.of(new InventoryImportService.ImportItemRequest(
                                null,
                                5,
                                BigDecimal.valueOf(500000),
                                InventoryImportService.ImportMode.NEW,
                                new InventoryImportService.NewProductRequest(
                                        "Sản phẩm kiểm tra lỗi",
                                        "Nike",
                                        sport.getId(),
                                        "SHOES",
                                        BigDecimal.valueOf(500000),
                                        "41",
                                        null,
                                        5,
                                        "https://example.com/test.jpg"
                                )
                        ))
                ),
                admin.getId(),
                admin.getUsername(),
                null
        );

        Long variantId = receipt.getItems().get(0).getVariantId();
        ProductVariant variant = inventoryService.getVariantInventory(variantId);
        String spId = variant.getSalespointProductId();

        // Simulate the legacy SQL dump bug: metric=1 and bare numeric price without "VND "
        jdbcTemplate.update("UPDATE product SET metric = 1, price = '500000' WHERE product_id = ?", spId);

        // Unhandled JPA MonetaryParseException must return 500 JSON (NOT empty 401!)
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500));

        // Run the SalespointConfig startup repair runner
        repairLegacySalespointData.run();

        // Now GET /api/products and stock updates succeed cleanly
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk());
        assertThat(inventoryService.addStock(variantId, 2, "AFTER_REPAIR").getStock()).isEqualTo(7);
    }
}
