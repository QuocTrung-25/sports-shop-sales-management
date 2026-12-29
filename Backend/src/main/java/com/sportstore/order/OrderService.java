package com.sportstore.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.sportstore.cart.CartService;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.ProductVariantRepository.VariantImage;
import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.inventory.InventoryService;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserManagementService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderService {
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999999.99");

    private final OrderRepository orders;
    private final ProductVariantRepository variants;
    private final CustomerRepository customers;
    private final UserManagementService users;
    private final CartService carts;
    private final InventoryService inventory;
    private final SepayCheckoutRepository checkoutSessions;

    public OrderService(OrderRepository orders, ProductVariantRepository variants,
                        CustomerRepository customers, UserManagementService users, CartService carts, InventoryService inventory,
                        SepayCheckoutRepository checkoutSessions) {
        this.orders = orders;
        this.variants = variants;
        this.customers = customers;
        this.users = users;
        this.carts = carts;
        this.inventory = inventory;
        this.checkoutSessions = checkoutSessions;
    }

    @Transactional
    public PurchaseOrder placeOnlineOrder(String accountId, OnlineOrderRequest request) {
        PreparedCheckout checkout = prepareCheckout(accountId, request);
        PurchaseOrder existing = findMatchingOrder(checkout);
        if (existing != null) return existing;
        if ("TRANSFER".equals(checkout.paymentMethod())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hãy thanh toán qua SePay trước khi tạo đơn online.");
        }
        if (checkoutSessions.existsById(checkout.invoice())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã yêu cầu đang được dùng cho thanh toán SePay.");
        }
        PurchaseOrder order = buildOrder(checkout);
        deductStock(order);
        order.markStockDeductedAtCheckout();
        PurchaseOrder saved = orders.save(order);
        carts.removePurchased(checkout.buyerId(), checkout.quantities());
        return saved;
    }

    PreparedCheckout prepareCheckout(String accountId, OnlineOrderRequest request) {
        String name = required(request.recipientName(), 150, "tên người nhận");
        String phone = required(request.recipientPhone(), 20, "số điện thoại");
        String email = request.recipientEmail() == null ? null : request.recipientEmail().strip();
        if (email != null && !UserManagementService.isValidEmail(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email người nhận không hợp lệ.");
        }
        String address = required(request.shippingAddress(), 255, "địa chỉ giao hàng");
        String note = request.note() == null ? "" : request.note().strip();
        if (note.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ghi chú không được vượt quá 500 ký tự.");
        }
        String savedNote = note.isEmpty() ? null : note;
        String requestedMethod = request.paymentMethod() == null ? null : validPaymentMethod(request.paymentMethod());
        Map<String, Integer> quantities = quantities(request.items());
        if (request.requestId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã yêu cầu đặt hàng.");
        }
        // Serialize checkouts for one account, including retries and first-time customer profiles.
        UserAccount buyer = users.lockBuyer(accountId);
        String recipientEmail = email != null ? email
                : (UserManagementService.isValidEmail(buyer.getEmail()) ? buyer.getEmail() : null);
        Customer customer = customers.findByUserId(buyer.getId())
                .orElseGet(() -> createCustomer(buyer, phone));

        UUID orderId = UUID.nameUUIDFromBytes(("online-order:" + buyer.getId() + ":" + request.requestId())
                .getBytes(StandardCharsets.UTF_8));
        return new PreparedCheckout(orderId, buyer.getId(), customer.getId(), name, phone, recipientEmail, email,
                address, savedNote, requestedMethod, quantities);
    }

    PurchaseOrder findMatchingOrder(PreparedCheckout checkout) {
        PurchaseOrder existing = orders.findById(checkout.orderId().toString()).orElse(null);
        if (existing != null) {
            if (!existing.matches(checkout.customerId(), checkout.recipientName(), checkout.recipientPhone(),
                    checkout.requestedEmail(), checkout.shippingAddress(), checkout.note(), checkout.paymentMethod(),
                    checkout.quantities())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã yêu cầu đã dùng cho một đơn hàng khác.");
            }
        }
        return existing;
    }

    PurchaseOrder buildOrder(PreparedCheckout checkout) {
        Map<String, ProductVariant> available = variants.findAllById(checkout.quantities().keySet()).stream()
                .collect(Collectors.toMap(variant -> variant.getId().toLowerCase(Locale.ROOT), Function.identity()));
        PurchaseOrder order = emptyOrder(checkout);
        checkout.quantities().forEach((variantId, quantity) -> addItem(order, available.get(variantId), quantity));
        if (order.getTotalAmount().compareTo(MAX_TOTAL) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tổng tiền vượt giới hạn của một đơn hàng.");
        }
        return order;
    }

    PurchaseOrder emptyOrder(PreparedCheckout checkout) {
        return new PurchaseOrder(checkout.orderId(), checkout.customerId(), checkout.recipientName(),
                checkout.recipientPhone(), checkout.recipientEmail(), checkout.shippingAddress(),
                checkout.note(), checkout.paymentMethod() == null ? "COD" : checkout.paymentMethod());
    }

    void requireStock(PurchaseOrder order) {
        if (!hasStock(order)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Một sản phẩm trong đơn không đủ số lượng trong kho.");
        }
    }

    PurchaseOrder savePaidCheckout(PurchaseOrder order, PreparedCheckout checkout) {
        // Stock may have changed while the buyer was at SePay. A captured payment must still be recorded.
        if (hasStock(order)) {
            deductStock(order);
            order.markStockDeductedAtCheckout();
        }
        PurchaseOrder saved = orders.save(order);
        carts.removePurchased(checkout.buyerId(), checkout.quantities());
        return saved;
    }

    private boolean hasStock(PurchaseOrder order) {
        return order.getItems().stream().sorted(Comparator.comparing(OrderItem::getVariantId))
                .allMatch(item -> inventory.hasStockForOrder(item.getVariantId(), item.getQuantity()));
    }

    @Transactional(readOnly = true)
    public List<OrderSummary> getBuyerOrders(String accountId) {
        String userId = users.requireBuyer(accountId).getId();
        return customers.findByUserId(userId)
                .map(customer -> {
                    List<PurchaseOrder> placed = orders.findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(customer.getId(), "ONLINE");
                    Map<String, String> images = productImages(placed);
                    return placed.stream().map(order -> summary(order, images)).toList();
                })
                .orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public OrderDetail getBuyerOrder(String accountId, String id) {
        String customerId = customerId(users.requireBuyer(accountId));
        PurchaseOrder order = orders.findByIdAndCustomerIdAndChannel(id, customerId, "ONLINE")
                .orElseThrow(OrderService::missingOrder);
        return new OrderDetail(order.getId(), order.getOrderCode(), order.getChannel(), order.getStatus(),
                order.getTotalAmount(), order.getCreatedAt(), order.getRecipientName(), order.getRecipientPhone(),
                order.getRecipientEmail(), order.getShippingAddress(), order.getNote(), order.getPaymentMethod(), order.paymentStatus(),
                lines(order, productImages(List.of(order))));
    }

    @Transactional
    public OrderSummary cancelBuyerOrder(String accountId, String id) {
        PurchaseOrder order = lockPendingOrder(accountId, id);
        order.requireNoPaymentToCancelOrChange();
        if (order.wasStockDeductedAtCheckout()) {
            order.getItems().stream().sorted(Comparator.comparing(OrderItem::getVariantId))
                    .forEach(item -> inventory.restoreForOrder(item.getVariantId(), item.getQuantity()));
        }
        order.cancel();
        return summary(order, productImages(List.of(order)));
    }

    @Transactional
    public PaymentResult setBuyerPayment(String accountId, String id, String method) {
        String paymentMethod = validPaymentMethod(method);
        PurchaseOrder order = lockPendingOrder(accountId, id);
        order.requireNoPaymentToCancelOrChange();
        if ("TRANSFER".equals(paymentMethod) && !"TRANSFER".equals(order.getPaymentMethod())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hãy bắt đầu thanh toán SePay từ giỏ hàng.");
        }
        order.setPaymentMethod(paymentMethod);
        return new PaymentResult(order.getId(), order.getPaymentMethod(), order.paymentStatus());
    }

    @Transactional(readOnly = true)
    public List<OrderSummary> getStaffOnlineOrders() {
        List<PurchaseOrder> placed = orders.findByChannelOrderByCreatedAtDescIdDesc("ONLINE");
        Map<String, String> images = productImages(placed);
        return placed.stream().map(order -> summary(order, images)).toList();
    }

    @Transactional
    public OrderSummary confirmStaffOrder(String id, String sellerId) {
        PurchaseOrder order = lockStaffOrder(id, "PENDING");
        if (!order.wasStockDeductedAtCheckout()) deductStock(order);
        order.confirm(sellerId);
        return summary(order, productImages(List.of(order)));
    }

    @Transactional
    public OrderSummary completeStaffOrder(String id, String sellerId) {
        PurchaseOrder order = lockStaffOrder(id, "CONFIRMED");
        if (!order.paid()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn phải được thanh toán trước khi hoàn tất.");
        }
        order.complete(sellerId);
        return summary(order, productImages(List.of(order)));
    }

    private PurchaseOrder lockStaffOrder(String id, String expectedStatus) {
        PurchaseOrder order = orders.findByIdForUpdate(id).filter(candidate -> "ONLINE".equals(candidate.getChannel()))
                .orElseThrow(OrderService::missingOrder);
        if (!expectedStatus.equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trạng thái đơn hàng đã thay đổi.");
        }
        return order;
    }

    private static String validPaymentMethod(String method) {
        if (!"COD".equals(method) && !"TRANSFER".equals(method)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chọn COD hoặc Chuyển khoản.");
        }
        return method;
    }

    private PurchaseOrder lockPendingOrder(String accountId, String id) {
        String customerId = customerId(users.lockBuyer(accountId));
        PurchaseOrder order = orders.lockOnlineOrder(id, customerId).orElseThrow(OrderService::missingOrder);
        if (!"PENDING".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn hàng không còn chờ xác nhận.");
        }
        return order;
    }

    private String customerId(UserAccount buyer) {
        return customers.findByUserId(buyer.getId()).map(Customer::getId).orElseThrow(OrderService::missingOrder);
    }

    private static ResponseStatusException missingOrder() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng.");
    }

    private void deductStock(PurchaseOrder order) {
        order.getItems().stream().sorted(Comparator.comparing(OrderItem::getVariantId)).forEach(item ->
                inventory.deductForOrder(item.getVariantId(), item.getQuantity(), item.getProductName() + " (" + item.getSizeLabel() + ")"));
    }

    private static OrderSummary summary(PurchaseOrder order, Map<String, String> images) {
        return new OrderSummary(order.getId(), order.getOrderCode(), order.getChannel(), order.getStatus(),
                order.getTotalAmount(), order.getCreatedAt(), order.getPaymentMethod(), order.paymentStatus(), lines(order, images));
    }

    private Map<String, String> productImages(List<PurchaseOrder> placed) {
        List<String> ids = placed.stream().flatMap(order -> order.getItems().stream())
                .map(OrderItem::getVariantId).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return variants.findImagesByVariantId(ids).stream()
                .collect(Collectors.toMap(VariantImage::getVariantId, VariantImage::getImageUrl));
    }

    private static List<OrderLine> lines(PurchaseOrder order, Map<String, String> images) {
        return order.getItems().stream()
                .map(item -> new OrderLine(item.getVariantId(), item.getProductName(), item.getSizeLabel(),
                        item.getQuantity(), item.getUnitPrice(),
                        item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())), images.get(item.getVariantId())))
                .toList();
    }

    private static void addItem(PurchaseOrder order, ProductVariant variant, int quantity) {
        if (variant == null || !variant.getProduct().isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Một sản phẩm trong giỏ đã ngừng bán.");
        }
        String label = variant.getProduct().getName() + " (" + variant.getSizeLabel() + ")";
        BigDecimal price = variant.salePrice();
        if (price == null || price.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, label + " chưa có giá hợp lệ.");
        }
        order.addItem(variant, quantity, price);
    }

    private Customer createCustomer(UserAccount buyer, String recipientPhone) {
        String phone = buyer.getPhone() == null || buyer.getPhone().isBlank() ? recipientPhone : buyer.getPhone();
        if (customers.existsByPhone(phone)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Số điện thoại đã thuộc về hồ sơ khách hàng khác.");
        }
        Customer customer = new Customer();
        customer.setUserId(buyer.getId());
        customer.setName(buyer.getFullName());
        customer.setPhone(phone);
        return customers.saveAndFlush(customer);
    }

    private static Map<String, Integer> quantities(List<OrderLineRequest> items) {
        if (items == null || items.isEmpty() || items.size() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đơn hàng phải có từ 1 đến 100 dòng sản phẩm.");
        }
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (OrderLineRequest item : items) {
            if (item == null || item.quantity() == null || !item.quantity().isIntegralNumber()
                    || !item.quantity().canConvertToInt() || item.quantity().intValue() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Biến thể hoặc số lượng không hợp lệ.");
            }
            if (quantities.putIfAbsent(variantId(item.variantId()), item.quantity().intValue()) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Biến thể bị trùng trong đơn hàng.");
            }
        }
        return quantities;
    }

    private static String variantId(String value) {
        if (value != null && value.length() == 36) {
            try {
                return UUID.fromString(value).toString();
            } catch (IllegalArgumentException ignored) {
                // Report malformed request IDs consistently with other invalid cart data.
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã biến thể không hợp lệ.");
    }

    private static String required(String value, int maxLength, String label) {
        String result = value == null ? "" : value.strip();
        if (result.isEmpty() || result.length() > maxLength) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng kiểm tra " + label + ".");
        }
        return result;
    }

    public record OnlineOrderRequest(UUID requestId, String recipientName, String recipientPhone,
                                     String recipientEmail, String shippingAddress, String note, String paymentMethod, List<OrderLineRequest> items) {}
    record PreparedCheckout(UUID orderId, String buyerId, String customerId, String recipientName, String recipientPhone,
                            String recipientEmail, String requestedEmail, String shippingAddress, String note,
                            String paymentMethod, Map<String, Integer> quantities) {
        String invoice() { return orderId.toString().replace("-", ""); }
    }
    public record OrderLineRequest(String variantId, JsonNode quantity) {}
    public record OrderSummary(String id, String orderCode, String channel, String status, BigDecimal totalAmount,
                               Instant createdAt, String paymentMethod, String paymentStatus, List<OrderLine> items) {}
    public record OrderDetail(String id, String orderCode, String channel, String status, BigDecimal totalAmount,
                              Instant createdAt, String recipientName, String recipientPhone, String recipientEmail, String shippingAddress,
                              String note, String paymentMethod, String paymentStatus, List<OrderLine> items) {}
    public record OrderLine(String variantId, String productName, String sizeLabel, int quantity, BigDecimal unitPrice,
                            BigDecimal lineTotal, String imageUrl) {}
    public record PaymentResult(String orderId, String paymentMethod, String paymentStatus) {}
}
