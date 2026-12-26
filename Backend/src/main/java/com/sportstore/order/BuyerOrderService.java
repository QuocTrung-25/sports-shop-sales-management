package com.sportstore.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.cart.CartService;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.inventory.InventoryService;
import com.sportstore.user.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BuyerOrderService {
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999999.99");
    private final OrderRepository orders;
    private final ProductVariantRepository variants;
    private final CustomerRepository customers;
    private final UserManagementService users;
    private final CartService carts;
    private final InventoryService inventory;

    public BuyerOrderService(OrderRepository orders, ProductVariantRepository variants,
                             CustomerRepository customers, UserManagementService users,
                             CartService carts, InventoryService inventory) {
        this.orders = orders;
        this.variants = variants;
        this.customers = customers;
        this.users = users;
        this.carts = carts;
        this.inventory = inventory;
    }

    @Transactional
    public OrderResponse place(String username, Request request) {
        String name = required(request.recipientName(), 150, "tên người nhận");
        String phone = required(request.recipientPhone(), 20, "số điện thoại");
        String address = required(request.shippingAddress(), 255, "địa chỉ giao hàng");
        String note = request.note() == null ? null : request.note().strip();
        if (note != null && note.length() > 500) throw invalid("Ghi chú không được vượt quá 500 ký tự.");
        if (note != null && note.isEmpty()) note = null;
        PaymentMethod method = request.paymentMethod() == null ? PaymentMethod.COD : paymentMethod(request.paymentMethod());
        Map<Long, Integer> quantities = quantities(request.items());
        if (request.requestId() == null) throw invalid("Thiếu mã yêu cầu đặt hàng.");

        var buyer = users.lockBuyer(username);
        Customer customer = customers.findByUserId(buyer.getId()).orElseGet(() -> {
            Customer profile = new Customer();
            profile.setUserId(buyer.getId());
            profile.setFullName(buyer.getFullName());
            profile.setPhone(buyer.getPhone() == null || buyer.getPhone().isBlank() ? phone : buyer.getPhone());
            return customers.saveAndFlush(profile);
        });
        String code = "ON-" + UUID.nameUUIDFromBytes(("buyer:" + buyer.getId() + ":" + request.requestId())
                .getBytes(StandardCharsets.UTF_8)).toString().replace("-", "").substring(0, 26);
        StoreOrder existing = orders.findByOrderCode(code).orElse(null);
        if (existing != null) {
            boolean matches = customer.getId().equals(existing.getCustomerId()) && existing.getChannel() == OrderChannel.ONLINE
                    && name.equals(existing.getRecipientName()) && phone.equals(existing.getRecipientPhone())
                    && address.equals(existing.getShippingAddress()) && Objects.equals(note, existing.getNote())
                    && (request.paymentMethod() == null || method == existing.getPaymentMethod())
                    && existing.getItems().size() == quantities.size()
                    && existing.getItems().stream().allMatch(item -> quantities.getOrDefault(item.getVariantId(), 0) == item.getQuantity());
            if (!matches) throw conflict("Mã yêu cầu đã dùng cho một đơn khác.");
            return OrderService.toResponse(existing);
        }

        StoreOrder order = new StoreOrder();
        order.setOrderCode(code);
        order.setChannel(OrderChannel.ONLINE);
        order.setCustomerId(customer.getId());
        order.setRecipientName(name);
        order.setRecipientPhone(phone);
        order.setShippingAddress(address);
        order.setNote(note);
        order.setPaymentMethod(method);
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(order.getCreatedAt());

        BigDecimal total = BigDecimal.ZERO;
        for (var entry : quantities.entrySet()) {
            var variant = variants.findById(entry.getKey()).orElseThrow(() -> conflict("Biến thể không còn bán."));
            BigDecimal price = variant.salePrice();
            int quantity = entry.getValue();
            if (!variant.getProduct().isActive() || price == null || price.signum() < 0
                    || inventory.getStock(variant.getId()) < quantity) {
                throw conflict(variant.getSku() + " không đủ tồn hoặc không còn bán.");
            }
            StoreOrderItem item = new StoreOrderItem();
            item.setVariantId(variant.getId());
            item.setProductName(variant.getProduct().getName());
            item.setSizeLabel(variant.getSizeLabel());
            item.setUnitPrice(price);
            item.setQuantity(quantity);
            order.addItem(item);
            total = total.add(price.multiply(BigDecimal.valueOf(quantity)));
        }
        if (total.compareTo(MAX_TOTAL) > 0) throw invalid("Tổng tiền vượt giới hạn của một đơn hàng.");
        order.setSubtotalAmount(total);
        order.setTotalAmount(total);
        StoreOrder saved = orders.save(order);
        carts.removePurchased(buyer.getId(), quantities);
        return OrderService.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> list(String username) {
        var buyer = users.requireBuyer(username);
        return customers.findByUserId(buyer.getId())
                .map(customer -> orders.findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(customer.getId(), OrderChannel.ONLINE)
                        .stream().map(OrderService::toResponse).toList())
                .orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(String username, Long id) {
        var buyer = users.requireBuyer(username);
        return customers.findByUserId(buyer.getId())
                .flatMap(customer -> orders.findByIdAndCustomerIdAndChannel(id, customer.getId(), OrderChannel.ONLINE))
                .map(OrderService::toResponse).orElseThrow(BuyerOrderService::missing);
    }

    @Transactional
    public OrderResponse cancel(String username, Long id) {
        StoreOrder order = lockPending(username, id);
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        return OrderService.toResponse(order);
    }

    @Transactional
    public PaymentResult payment(String username, Long id, String value) {
        PaymentMethod method = paymentMethod(value);
        StoreOrder order = lockPending(username, id);
        order.setPaymentMethod(method);
        order.setUpdatedAt(LocalDateTime.now());
        return new PaymentResult(order.getId(), method, method == PaymentMethod.TRANSFER ? "SIMULATED" : "PENDING");
    }

    private StoreOrder lockPending(String username, Long id) {
        var buyer = users.lockBuyer(username);
        Long customerId = customers.findByUserId(buyer.getId()).map(Customer::getId).orElseThrow(BuyerOrderService::missing);
        StoreOrder order = orders.findByIdForUpdate(id)
                .filter(candidate -> customerId.equals(candidate.getCustomerId()) && candidate.getChannel() == OrderChannel.ONLINE)
                .orElseThrow(BuyerOrderService::missing);
        if (order.getStatus() != OrderStatus.PENDING) throw conflict("Đơn hàng không còn chờ xác nhận.");
        return order;
    }

    private static Map<Long, Integer> quantities(List<Line> lines) {
        if (lines == null || lines.isEmpty() || lines.size() > 100) throw invalid("Đơn hàng phải có từ 1 đến 100 dòng.");
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (Line line : lines) {
            if (line == null || line.variantId() == null || line.variantId() <= 0 || line.quantity() == null
                    || !line.quantity().isIntegralNumber() || !line.quantity().canConvertToInt()
                    || line.quantity().intValue() < 1) throw invalid("Biến thể hoặc số lượng không hợp lệ.");
            if (quantities.putIfAbsent(line.variantId(), line.quantity().intValue()) != null) {
                throw invalid("Biến thể bị trùng trong đơn hàng.");
            }
        }
        return quantities;
    }

    private static String required(String value, int max, String label) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty() || text.length() > max) throw invalid("Vui lòng kiểm tra " + label + ".");
        return text;
    }

    private static PaymentMethod paymentMethod(String value) {
        if ("COD".equals(value)) return PaymentMethod.COD;
        if ("TRANSFER".equals(value)) return PaymentMethod.TRANSFER;
        throw invalid("Chọn COD hoặc Chuyển khoản.");
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng.");
    }

    public record Request(UUID requestId, String recipientName, String recipientPhone, String shippingAddress,
                          String note, String paymentMethod, List<Line> items) {}
    public record Line(Long variantId, JsonNode quantity) {}
    public record PaymentResult(Long orderId, PaymentMethod paymentMethod, String paymentStatus) {}
}
