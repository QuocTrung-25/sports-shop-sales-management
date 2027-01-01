package com.sportstore.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.HexFormat;

import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.config.ApiException;
import com.sportstore.customer.Customer;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.inventory.InventoryService;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final OrderRepository orders;
    private final ProductVariantRepository variants;
    private final InventoryService inventory;
    private final SportProductRepository products;
    private final CustomerRepository customers;
    private final UserAccountRepository users;

    public OrderService(OrderRepository orders,
                        ProductVariantRepository variants,
                        InventoryService inventory,
                        CustomerRepository customers,
                        UserAccountRepository users,
                        SportProductRepository products) {
        this.orders = orders;
        this.variants = variants;
        this.inventory = inventory;
        this.customers = customers;
        this.users = users;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> searchOrders(String channelValue,
                                            String statusValue,
                                            Long customerId,
                                            LocalDate from,
                                            LocalDate to,
                                            String query) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngày bắt đầu không được sau ngày kết thúc.");
        }

        String search = query == null || query.isBlank() ? null : query.trim();
        return responses(orders.search(
                        parseChannel(channelValue),
                        parseStatus(statusValue),
                        customerId,
                        null,
                        from != null ? from.atStartOfDay() : null,
                        to != null ? to.atTime(LocalTime.MAX) : null,
                        search));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> searchSellerOrders(String username, String channelValue, String statusValue,
                                                  LocalDate from, LocalDate to, String query) {
        Long sellerId = requireSeller(username).getId();
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngày bắt đầu không được sau ngày kết thúc.");
        }
        String search = query == null || query.isBlank() ? null : query.trim();
        return responses(orders.search(parseChannel(channelValue), parseStatus(statusValue), null, sellerId,
                        from != null ? from.atStartOfDay() : null,
                        to != null ? to.atTime(LocalTime.MAX) : null, search));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> searchUnassignedOnlineOrders(String statusValue, LocalDate from, LocalDate to,
                                                            String query) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngày bắt đầu không được sau ngày kết thúc.");
        }
        String search = query == null || query.isBlank() ? null : query.trim();
        return responses(orders.searchUnassignedOnlineOrders(parseStatus(statusValue),
                        from != null ? from.atStartOfDay() : null,
                        to != null ? to.atTime(LocalTime.MAX) : null, search));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> searchSellerCustomerOrders(Long customerId, String username) {
        Long sellerId = requireSeller(username).getId();
        return responses(orders.search(null, null, customerId, sellerId, null, null, null));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        StoreOrder order = orders.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng với ID: " + id));
        return response(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse getSellerOrder(Long id, String username) {
        Long sellerId = requireSeller(username).getId();
        StoreOrder order = orders.findById(id)
                .filter(candidate -> sellerId.equals(candidate.getSellerId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng của gian hàng."));
        return response(order);
    }

    @Transactional
    public OrderResponse createPosOrder(PosOrderRequest request, String username, String idempotencyKey) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giỏ hàng không được để trống.");
        }
        if (!request.paymentConfirmed()) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "Chưa xác nhận đã nhận thanh toán.");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Idempotency-Key không hợp lệ.");
        }

        String orderCode = posOrderCode(idempotencyKey.trim());
        StoreOrder previousAttempt = orders.findByOrderCode(orderCode).orElse(null);
        if (previousAttempt != null) {
            return response(previousAttempt);
        }

        UserAccount seller = requireActiveUser(username);
        PaymentMethod paymentMethod = parsePaymentMethod(request.paymentMethod());
        if (paymentMethod == PaymentMethod.COD) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Đơn POS chỉ hỗ trợ thanh toán tiền mặt hoặc chuyển khoản.");
        }

        Map<Long, Integer> requestedQuantities = aggregateItems(request.items());
        Customer customer = request.customerId() == null
                ? null
                : customers.findByIdForUpdate(request.customerId())
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy khách hàng đã chọn."));

        List<PreparedLine> lines = new ArrayList<>();
        BigDecimal subtotal = ZERO;
        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            ProductVariant variant = variants.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                            "Không tìm thấy biến thể với ID: " + entry.getKey()));
            SportProduct product = variant.getProduct();
            if (product == null || !product.isActive() || !products.hasOwner(product.getId())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Sản phẩm của SKU " + variant.getSku() + " đã ngừng kinh doanh.");
            }
            if ("ONLINE".equals(product.getSalesChannel())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Sản phẩm của SKU " + variant.getSku() + " chỉ bán online.");
            }
            if ("ROLE_SELLER".equals(seller.getRole()) && !seller.getId().equals(product.getSellerId())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Bạn chỉ được bán sản phẩm thuộc gian hàng của mình (SKU " + variant.getSku() + ").");
            }

            int available = inventory.getStock(variant.getId());
            if (available < entry.getValue()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "SKU " + variant.getSku() + " không đủ tồn kho (còn " + available
                                + ", cần " + entry.getValue() + ").");
            }

            BigDecimal unitPrice = variant.salePrice();
            if (unitPrice == null || unitPrice.compareTo(ZERO) < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "Giá bán của SKU " + variant.getSku() + " không hợp lệ.");
            }
            subtotal = subtotal.add(unitPrice.multiply(BigDecimal.valueOf(entry.getValue())));
            lines.add(new PreparedLine(variant, entry.getValue(), unitPrice));
        }

        BigDecimal discount = request.discountAmount() == null ? ZERO : request.discountAmount();
        if (discount.compareTo(ZERO) < 0 || discount.compareTo(subtotal) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giảm giá phải từ 0 đến không vượt quá tiền hàng.");
        }

        for (PreparedLine line : lines) {
            inventory.deductStock(line.variant().getId(), line.quantity(), "POS:" + orderCode);
        }

        LocalDateTime now = LocalDateTime.now();
        StoreOrder order = new StoreOrder();
        order.setOrderCode(orderCode);
        order.setChannel(OrderChannel.POS);
        order.setCustomerId(customer != null ? customer.getId() : null);
        order.setSellerId(seller.getId());
        order.setRecipientName(customer != null ? customer.getFullName() : "Khách lẻ");
        order.setRecipientPhone(customer != null ? customer.getPhone() : "");
        order.setPaymentMethod(paymentMethod);
        order.setStatus(OrderStatus.COMPLETED);
        order.setSubtotalAmount(subtotal);
        order.setDiscountAmount(discount);
        order.setTotalAmount(subtotal.subtract(discount));
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        order.markPaid();
        for (PreparedLine line : lines) {
            StoreOrderItem item = new StoreOrderItem();
            item.setVariantId(line.variant().getId());
            item.setProductName(line.variant().getProductName());
            item.setSizeLabel(line.variant().getSizeLabel());
            item.setQuantity(line.quantity());
            item.setUnitPrice(line.unitPrice());
            item.setBasePriceSnapshot(line.variant().getProduct().getBasePrice());
            order.addItem(item);
        }

        StoreOrder saved = orders.saveAndFlush(order);
        addCustomerSpend(customer, saved.getTotalAmount());
        return response(saved);
    }

    @Transactional
    public OrderResponse confirmOnlineOrder(Long id, String username) {
        StoreOrder order = requireLockedOrder(id);
        requireOnlineStatus(order, OrderStatus.PENDING);
        UserAccount seller = requireActiveUser(username);
        ensureSellerOwnsOrder(order, seller);
        if (!order.wasStockDeductedAtCheckout()) {
            Map<Long, Integer> quantities = quantitiesFromOrder(order);

            List<ProductVariant> lockedVariants = lockVariants(quantities);
            validateAvailableStock(lockedVariants, quantities);
            for (ProductVariant variant : lockedVariants) {
                inventory.deductStock(variant.getId(), quantities.get(variant.getId()), "ORDER:" + order.getOrderCode());
            }
        }

        order.setStatus(OrderStatus.CONFIRMED);
        order.setSellerId(seller.getId());
        order.setUpdatedAt(LocalDateTime.now());
        return response(orders.save(order));
    }

    @Transactional
    public OrderResponse rejectOnlineOrder(Long id, String username) {
        StoreOrder order = requireLockedOrder(id);
        requireOnlineStatus(order, OrderStatus.PENDING);
        UserAccount seller = requireActiveUser(username);
        ensureSellerOwnsOrder(order, seller);
        requireUnpaidForCancel(order);
        if (order.wasStockDeductedAtCheckout()) restoreStock(order);
        order.setStatus(OrderStatus.CANCELLED);
        order.setSellerId(seller.getId());
        order.setUpdatedAt(LocalDateTime.now());
        return response(orders.save(order));
    }

    @Transactional
    public OrderResponse cancelConfirmedOrder(Long id, String username) {
        StoreOrder order = requireLockedOrder(id);
        requireOnlineStatus(order, OrderStatus.CONFIRMED);
        UserAccount seller = requireActiveUser(username);
        ensureSellerOwnsOrder(order, seller);
        requireUnpaidForCancel(order);
        restoreStock(order);
        order.setStatus(OrderStatus.CANCELLED);
        order.setSellerId(seller.getId());
        order.setUpdatedAt(LocalDateTime.now());
        return response(orders.save(order));
    }

    @Transactional
    public OrderResponse completeOnlineOrder(Long id, String username) {
        StoreOrder order = requireLockedOrder(id);
        requireOnlineStatus(order, OrderStatus.CONFIRMED);
        UserAccount seller = requireActiveUser(username);
        ensureSellerOwnsOrder(order, seller);
        if (!order.paid()) {
            throw new ApiException(HttpStatus.CONFLICT, "Cần xác nhận đã thanh toán trước khi hoàn tất đơn.");
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setSellerId(seller.getId());
        order.setUpdatedAt(LocalDateTime.now());
        StoreOrder saved = orders.save(order);
        if (saved.getCustomerId() != null) {
            Customer customer = customers.findByIdForUpdate(saved.getCustomerId())
                    .orElse(null);
            addCustomerSpend(customer, saved.getTotalAmount());
        }
        return response(saved);
    }

    @Transactional
    public OrderResponse confirmUnassignedOnlineOrder(Long id, String username) {
        requireAdmin(username);
        StoreOrder order = requireLockedUnassignedOrder(id);
        requireOnlineStatus(order, OrderStatus.PENDING);
        if (!order.wasStockDeductedAtCheckout()) {
            Map<Long, Integer> quantities = quantitiesFromOrder(order);
            List<ProductVariant> lockedVariants = lockVariants(quantities);
            validateAvailableStock(lockedVariants, quantities);
            for (ProductVariant variant : lockedVariants) {
                inventory.deductStock(variant.getId(), quantities.get(variant.getId()),
                        "ORDER:" + order.getOrderCode());
            }
        }
        order.setStatus(OrderStatus.CONFIRMED);
        order.setUpdatedAt(LocalDateTime.now());
        return response(orders.save(order));
    }

    @Transactional
    public OrderResponse rejectUnassignedOnlineOrder(Long id, String username) {
        requireAdmin(username);
        StoreOrder order = requireLockedUnassignedOrder(id);
        requireOnlineStatus(order, OrderStatus.PENDING);
        requireUnpaidForCancel(order);
        if (order.wasStockDeductedAtCheckout()) restoreStock(order);
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        return response(orders.save(order));
    }

    @Transactional
    public OrderResponse cancelUnassignedOnlineOrder(Long id, String username) {
        requireAdmin(username);
        StoreOrder order = requireLockedUnassignedOrder(id);
        requireOnlineStatus(order, OrderStatus.CONFIRMED);
        requireUnpaidForCancel(order);
        restoreStock(order);
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        return response(orders.save(order));
    }

    @Transactional
    public OrderResponse completeUnassignedOnlineOrder(Long id, String username) {
        requireAdmin(username);
        StoreOrder order = requireLockedUnassignedOrder(id);
        requireOnlineStatus(order, OrderStatus.CONFIRMED);
        if (!order.paid()) {
            throw new ApiException(HttpStatus.CONFLICT, "Cần xác nhận đã thanh toán trước khi hoàn tất đơn.");
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setUpdatedAt(LocalDateTime.now());
        StoreOrder saved = orders.save(order);
        if (saved.getCustomerId() != null) {
            Customer customer = customers.findByIdForUpdate(saved.getCustomerId()).orElse(null);
            addCustomerSpend(customer, saved.getTotalAmount());
        }
        return response(saved);
    }

    private static void requireUnpaidForCancel(StoreOrder order) {
        if (order.paid() || order.hasPendingPayment()) {
            throw new ApiException(HttpStatus.CONFLICT, "Đơn đã thanh toán hoặc đang chờ kết quả từ cổng thanh toán.");
        }
    }

    private void restoreStock(StoreOrder order) {
        Map<Long, Integer> quantities = quantitiesFromOrder(order);
        List<ProductVariant> lockedVariants = lockVariants(quantities);
        for (ProductVariant variant : lockedVariants) {
            inventory.addStock(variant.getId(), quantities.get(variant.getId()), "CANCEL:" + order.getOrderCode());
        }
    }

    private StoreOrder requireLockedOrder(Long id) {
        return orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng với ID: " + id));
    }

    private StoreOrder requireLockedUnassignedOrder(Long id) {
        StoreOrder order = requireLockedOrder(id);
        if (order.getSellerId() != null || order.getChannel() != OrderChannel.ONLINE
                || orders.hasSellerOwnedProduct(order.getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng chưa có gian hàng.");
        }
        return order;
    }

    private void requireOnlineStatus(StoreOrder order, OrderStatus expected) {
        if (order.getChannel() != OrderChannel.ONLINE) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ đơn hàng Online mới có thể xử lý theo thao tác này.");
        }
        if (order.getStatus() != expected) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Không thể xử lý đơn " + order.getOrderCode() + " ở trạng thái " + order.getStatus() + ".");
        }
    }

    private UserAccount requireActiveUser(String username) {
        if (username == null || username.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Không xác định được nhân viên đang đăng nhập.");
        }
        return users.findByUsername(username)
                .filter(UserAccount::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Tài khoản nhân viên không hoạt động."));
    }

    private UserAccount requireSeller(String username) {
        UserAccount seller = requireActiveUser(username);
        if (!"ROLE_SELLER".equals(seller.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Tài khoản không phải seller.");
        }
        return seller;
    }

    private UserAccount requireAdmin(String username) {
        UserAccount admin = requireActiveUser(username);
        if (!"ROLE_ADMIN".equals(admin.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Chỉ admin mới được xử lý đơn chưa có gian hàng.");
        }
        return admin;
    }

    private void ensureSellerOwnsOrder(StoreOrder order, UserAccount staff) {
        if ("ROLE_SELLER".equals(staff.getRole()) && !staff.getId().equals(order.getSellerId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng của gian hàng.");
        }
    }

    private Map<Long, Integer> aggregateItems(List<PosOrderItemRequest> items) {
        Map<Long, Integer> quantities = new TreeMap<>();
        for (PosOrderItemRequest item : items) {
            if (item == null || item.variantId() == null || item.variantId() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Mỗi dòng hàng phải có variantId hợp lệ.");
            }
            if (item.quantity() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng mỗi dòng hàng phải lớn hơn 0.");
            }
            try {
                quantities.merge(item.variantId(), item.quantity(), Math::addExact);
            } catch (ArithmeticException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng sản phẩm vượt giới hạn cho phép.");
            }
        }
        return quantities;
    }

    private Map<Long, Integer> quantitiesFromOrder(StoreOrder order) {
        Map<Long, Integer> quantities = new TreeMap<>();
        for (StoreOrderItem item : order.getItems()) {
            if (item.getVariantId() == null || item.getQuantity() <= 0) {
                throw new ApiException(HttpStatus.CONFLICT, "Chi tiết đơn hàng không hợp lệ.");
            }
            try {
                quantities.merge(item.getVariantId(), item.getQuantity(), Math::addExact);
            } catch (ArithmeticException ex) {
                throw new ApiException(HttpStatus.CONFLICT, "Số lượng đơn hàng vượt giới hạn cho phép.");
            }
        }
        if (quantities.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Đơn hàng không có sản phẩm để xử lý.");
        }
        return quantities;
    }

    private List<ProductVariant> lockVariants(Map<Long, Integer> quantities) {
        List<ProductVariant> result = new ArrayList<>();
        for (Long variantId : quantities.keySet()) {
            result.add(variants.findByIdForUpdate(variantId)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                            "Biến thể " + variantId + " trong đơn không còn tồn tại.")));
        }
        return result;
    }

    private void validateAvailableStock(List<ProductVariant> lockedVariants, Map<Long, Integer> quantities) {
        List<String> shortages = new ArrayList<>();
        for (ProductVariant variant : lockedVariants) {
            int available = inventory.getStock(variant.getId());
            int requested = quantities.get(variant.getId());
            if (available < requested) {
                shortages.add(variant.getSku() + " (còn " + available + ", cần " + requested + ")");
            }
        }
        if (!shortages.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Không đủ tồn kho: " + String.join(", ", shortages) + ".");
        }
    }

    private void addCustomerSpend(Customer customer, BigDecimal amount) {
        if (customer == null || amount == null || amount.compareTo(ZERO) <= 0) return;
        BigDecimal current = customer.getTotalSpent() == null ? ZERO : customer.getTotalSpent();
        customer.setTotalSpent(current.add(amount));
        customers.save(customer);
    }

    private OrderChannel parseChannel(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return OrderChannel.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kênh đơn hàng không hợp lệ.");
        }
    }

    private OrderStatus parseStatus(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return OrderStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Trạng thái đơn hàng không hợp lệ.");
        }
    }

    private PaymentMethod parsePaymentMethod(String value) {
        if (value == null || value.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Phương thức thanh toán là bắt buộc.");
        }
        try {
            return PaymentMethod.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Phương thức thanh toán không hợp lệ.");
        }
    }

    private String posOrderCode(String idempotencyKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(idempotencyKey.getBytes(StandardCharsets.UTF_8));
            return "POS-" + HexFormat.of().formatHex(digest).substring(0, 24).toUpperCase();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Không thể tạo mã đơn POS.", ex);
        }
    }

    private OrderResponse response(StoreOrder order) {
        return toResponse(order, Map.of(), skuByVariantId(List.of(order)));
    }

    private List<OrderResponse> responses(List<StoreOrder> orders) {
        Map<Long, String> skus = skuByVariantId(orders);
        return orders.stream().map(order -> toResponse(order, Map.of(), skus)).toList();
    }

    private Map<Long, String> skuByVariantId(List<StoreOrder> orders) {
        List<Long> variantIds = orders.stream()
                .flatMap(order -> order.getItems().stream())
                .map(StoreOrderItem::getVariantId)
                .distinct()
                .toList();
        if (variantIds.isEmpty()) return Map.of();
        return variants.findSkusByVariantIdIn(variantIds).stream()
                .collect(java.util.stream.Collectors.toMap(
                        ProductVariantRepository.VariantSku::getVariantId,
                        ProductVariantRepository.VariantSku::getSku));
    }

    static OrderResponse toResponse(
            StoreOrder order, Map<Long, String> images, Map<Long, String> skus) {
        List<OrderResponse.OrderItemResponse> items = order.getItems().stream()
                .map(item -> new OrderResponse.OrderItemResponse(
                        item.getVariantId(),
                        item.getProductName(),
                        skus.get(item.getVariantId()),
                        item.getSizeLabel(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getBasePriceSnapshot(),
                        item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())),
                        images.get(item.getVariantId())))
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getOrderCode(),
                order.getChannel().name(),
                order.getCustomerId(),
                order.getSellerId(),
                order.getRecipientName(),
                order.getRecipientPhone(),
                order.getRecipientEmail(),
                order.getShippingAddress(),
                order.getNote(),
                order.getPaymentMethod().name(),
                order.paymentStatus(),
                order.getStatus().name(),
                order.getSubtotalAmount(),
                order.getDiscountAmount(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items);
    }

    private record PreparedLine(ProductVariant variant, int quantity, BigDecimal unitPrice) {
    }
}
