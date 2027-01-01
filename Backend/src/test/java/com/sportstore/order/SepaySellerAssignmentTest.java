package com.sportstore.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sportstore.catalog.CatalogService;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.Sport;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportRepository;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class SepaySellerAssignmentTest {
    @Autowired private CatalogService catalog;
    @Autowired private SportRepository sports;
    @Autowired private UserAccountRepository users;
    @Autowired private BuyerOrderService buyerOrders;
    @Autowired private SepayOrderCheckoutService checkouts;
    @Autowired private SepayCheckoutRepository sessions;
    @Autowired private SepayPaymentService payments;
    @Autowired private OrderRepository orders;
    @Autowired private OrderService sellerOrders;
    @Autowired private ObjectMapper json;

    private UserAccount buyer;
    private UserAccount seller;
    private UserAccount otherSeller;
    private SportProduct product;

    @BeforeEach
    void createSellerProduct() {
        buyer = createAccount("sepay-buyer", "ROLE_CUSTOMER");
        seller = createAccount("sepay-seller", "ROLE_SELLER");
        otherSeller = createAccount("sepay-other-seller", "ROLE_SELLER");

        Sport sport = new Sport();
        sport.setName("Sepay seller test sport");
        sports.save(sport);

        ProductVariant variant = new ProductVariant();
        variant.setSizeLabel("M");
        variant.setStock(10);
        SportProduct draft = new SportProduct();
        draft.setName("Sepay seller test shirt");
        draft.setBrand("Sepay seller test brand");
        draft.setSport(sport.getName());
        draft.setType("CLOTHING");
        draft.setBasePrice(BigDecimal.valueOf(100000));
        draft.setImageUrl("https://example.test/shirt.jpg");
        draft.setVariants(List.of(variant));
        product = catalog.createSellerProduct(draft, seller.getUsername());
    }

    @Test
    void codAndSepayOrdersAreVisibleToTheSellerFromCheckout() {
        OrderResponse cod = buyerOrders.place(buyer.getId(), request("COD"));
        assertThat(cod.sellerId()).isEqualTo(seller.getId());

        SepayCheckoutSession checkout = startCheckout();
        // Ownership can change while the buyer is paying. Keep the original seller on the order.
        product.setSellerId(otherSeller.getId());
        StoreOrder paid = confirmPayment(checkout);

        assertThat(paid.getSellerId()).isEqualTo(seller.getId());
        assertThat(sellerOrders.searchSellerOrders(seller.getUsername(), "ONLINE", "PENDING", null, null, null))
                .extracting(OrderResponse::id).contains(cod.id(), paid.getId());
        assertThat(sellerOrders.searchSellerOrders(otherSeller.getUsername(), "ONLINE", "PENDING", null, null, null))
                .extracting(OrderResponse::id).doesNotContain(paid.getId());
    }

    @Test
    void checkoutStartedBeforeTheFixUsesTheCommonSellerOfItsVariants() throws Exception {
        SepayCheckoutSession checkout = startCheckout();
        ObjectNode legacySnapshot = (ObjectNode) json.readTree(checkout.snapshot());
        legacySnapshot.remove("sellerAssignment");
        sessions.saveAndFlush(new SepayCheckoutSession(checkout.invoice(), checkout.buyerId(),
                checkout.totalAmount(), json.writeValueAsString(legacySnapshot)));

        assertThat(confirmPayment(checkout).getSellerId()).isEqualTo(seller.getId());
    }

    private UserAccount createAccount(String username, String role) {
        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setFullName(username);
        account.setEmail(username + "@example.test");
        account.setPasswordHash("unused-by-this-test");
        account.setRole(role);
        return users.saveAndFlush(account);
    }

    private BuyerOrderService.Request request(String paymentMethod) {
        return new BuyerOrderService.Request(UUID.randomUUID(), "Buyer", "0900000001", null,
                "Test delivery address", null, paymentMethod,
                List.of(new BuyerOrderService.Line(product.getVariants().get(0).getId(), IntNode.valueOf(1))));
    }

    private SepayCheckoutSession startCheckout() {
        var result = checkouts.start(buyer.getId(), request("TRANSFER"), SepaySandboxClient.QrPaymentMethod.BANK_TRANSFER);
        return sessions.findById(result.checkoutId()).orElseThrow();
    }

    private StoreOrder confirmPayment(SepayCheckoutSession checkout) {
        String amount = checkout.totalAmount().toPlainString();
        ObjectNode notification = json.createObjectNode().put("notification_type", "ORDER_PAID");
        notification.putObject("order").put("order_invoice_number", checkout.invoice())
                .put("order_amount", amount).put("order_currency", "VND").put("order_status", "CAPTURED");
        notification.putObject("transaction").put("id", "test-" + checkout.invoice())
                .put("transaction_type", "PAYMENT").put("transaction_status", "APPROVED")
                .put("transaction_amount", amount).put("transaction_currency", "VND");
        payments.notify("local-test-ipn-key", notification);
        StoreOrder order = orders.findBySepayInvoice(checkout.invoice()).orElseThrow();
        assertThat(order.paid()).isTrue();
        return order;
    }
}
