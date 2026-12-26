package com.sportstore.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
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
import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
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

    public OrderService(OrderRepository orders, ProductVariantRepository variants,
                        CustomerRepository customers, UserManagementService users, CartService carts) {
        this.orders = orders;
        this.variants = variants;
        this.customers = customers;
        this.users = users;
        this.carts = carts;
    }

    @Transactional
    public PurchaseOrder placeOnlineOrder(String username, OnlineOrderRequest request) {
        String name = required(request.recipientName(), 150, "tên người nhận");
        String phone = required(request.recipientPhone(), 20, "số điện thoại");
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
        UserAccount buyer = users.lockBuyer(username);
        Customer customer = customers.findByUserId(buyer.getId())
                .orElseGet(() -> createCustomer(buyer, phone));

        UUID orderId = UUID.nameUUIDFromBytes(("online-order:" + buyer.getId() + ":" + request.requestId())
                .getBytes(StandardCharsets.UTF_8));
        PurchaseOrder existing = orders.findById(orderId.toString()).orElse(null);
        if (existing != null) {
            if (!existing.matches(customer.getId(), name, phone, address, savedNote, requestedMethod, quantities)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã yêu cầu đã dùng cho một đơn hàng khác.");
            }
            return existing;
        }

        Map<String, ProductVariant> available = variants.findAllById(quantities.keySet()).stream()
                .collect(Collectors.toMap(variant -> variant.getId().toLowerCase(Locale.ROOT), Function.identity()));
        PurchaseOrder order = new PurchaseOrder(orderId, customer.getId(), name, phone, address,
                savedNote, requestedMethod == null ? "COD" : requestedMethod);
        quantities.forEach((variantId, quantity) -> addItem(order, available.get(variantId), quantity));
        if (order.getTotalAmount().compareTo(MAX_TOTAL) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tổng tiền vượt giới hạn của một đơn hàng.");
        }
        PurchaseOrder saved = orders.save(order);
        carts.removePurchased(buyer.getId(), quantities);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<OrderSummary> getBuyerOrders(String username) {
        String userId = users.requireBuyer(username).getId();
        return customers.findByUserId(userId)
                .map(customer -> orders.findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(customer.getId(), "ONLINE")
                        .stream().map(OrderService::summary).toList())
                .orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public OrderDetail getBuyerOrder(String username, String id) {
        String customerId = customerId(users.requireBuyer(username));
        PurchaseOrder order = orders.findByIdAndCustomerIdAndChannel(id, customerId, "ONLINE")
                .orElseThrow(OrderService::missingOrder);
        List<OrderLine> items = order.getItems().stream()
                .map(item -> new OrderLine(item.getVariantId(), item.getProductName(), item.getSizeLabel(),
                        item.getQuantity(), item.getUnitPrice(),
                        item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))))
                .toList();
        return new OrderDetail(order.getId(), order.getOrderCode(), order.getChannel(), order.getStatus(),
                order.getTotalAmount(), order.getCreatedAt(), order.getRecipientName(), order.getRecipientPhone(),
                order.getShippingAddress(), order.getNote(), order.getPaymentMethod(), order.paymentStatus(), items);
    }

    @Transactional
    public OrderSummary cancelBuyerOrder(String username, String id) {
        PurchaseOrder order = lockPendingOrder(username, id);
        order.cancel();
        return summary(order);
    }

    @Transactional
    public PaymentResult setBuyerPayment(String username, String id, String method) {
        String paymentMethod = validPaymentMethod(method);
        PurchaseOrder order = lockPendingOrder(username, id);
        order.setPaymentMethod(paymentMethod);
        return new PaymentResult(order.getId(), order.getPaymentMethod(), order.paymentStatus());
    }

    private static String validPaymentMethod(String method) {
        if (!"COD".equals(method) && !"TRANSFER".equals(method)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chọn COD hoặc Chuyển khoản.");
        }
        return method;
    }

    private PurchaseOrder lockPendingOrder(String username, String id) {
        String customerId = customerId(users.lockBuyer(username));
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

    private static OrderSummary summary(PurchaseOrder order) {
        return new OrderSummary(order.getId(), order.getOrderCode(), order.getChannel(), order.getStatus(),
                order.getTotalAmount(), order.getCreatedAt(), order.getPaymentMethod(), order.paymentStatus());
    }

    private static void addItem(PurchaseOrder order, ProductVariant variant, int quantity) {
        if (variant == null || !variant.getProduct().isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Một sản phẩm trong giỏ đã ngừng bán.");
        }
        String label = variant.getProduct().getName() + " (" + variant.getSizeLabel() + ")";
        if (quantity > variant.getStock()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, label + " không đủ số lượng trong kho.");
        }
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
                                     String shippingAddress, String note, String paymentMethod, List<OrderLineRequest> items) {}
    public record OrderLineRequest(String variantId, JsonNode quantity) {}
    public record OrderSummary(String id, String orderCode, String channel, String status, BigDecimal totalAmount,
                               Instant createdAt, String paymentMethod, String paymentStatus) {}
    public record OrderDetail(String id, String orderCode, String channel, String status, BigDecimal totalAmount,
                              Instant createdAt, String recipientName, String recipientPhone, String shippingAddress,
                              String note, String paymentMethod, String paymentStatus, List<OrderLine> items) {}
    public record OrderLine(String variantId, String productName, String sizeLabel, int quantity, BigDecimal unitPrice,
                            BigDecimal lineTotal) {}
    public record PaymentResult(String orderId, String paymentMethod, String paymentStatus) {}
}
