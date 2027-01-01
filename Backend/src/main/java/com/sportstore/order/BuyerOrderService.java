package com.sportstore.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.cart.CartService;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportProductRepository;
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
    private final SportProductRepository products;
    private final SepayCheckoutRepository checkouts;

    public BuyerOrderService(OrderRepository orders, ProductVariantRepository variants,
                             CustomerRepository customers, UserManagementService users,
                             CartService carts, InventoryService inventory, SportProductRepository products,
                             SepayCheckoutRepository checkouts) {
        this.orders = orders;
        this.variants = variants;
        this.customers = customers;
        this.users = users;
        this.carts = carts;
        this.inventory = inventory;
        this.products = products;
        this.checkouts = checkouts;
    }

    @Transactional
    public OrderResponse place(Long accountId, Request request) {
        PreparedCheckout prepared = prepareCheckout(accountId, request);
        StoreOrder existing = findMatchingOrder(prepared);
        if (existing != null) return response(existing);
        if (prepared.paymentMethod() == PaymentMethod.TRANSFER) {
            throw invalid("Hãy thanh toán qua SePay trước khi tạo đơn online.");
        }
        if (checkouts.existsById(prepared.invoice())) throw conflict("Mã yêu cầu đã dùng để thanh toán SePay.");
        StoreOrder order = buildOrder(prepared);
        requireStock(order);
        deductStock(order);
        return response(save(order, prepared));
    }

    PreparedCheckout prepareCheckout(Long accountId, Request request) {
        String name = required(request.recipientName(), 150, "tên người nhận");
        String phone = required(request.recipientPhone(), 20, "số điện thoại");
        String email = request.recipientEmail() == null ? null : request.recipientEmail().strip();
        if (email != null && !UserManagementService.isValidEmail(email)) throw invalid("Email người nhận không hợp lệ.");
        String address = required(request.shippingAddress(), 255, "địa chỉ giao hàng");
        String note = request.note() == null ? null : request.note().strip();
        if (note != null && note.length() > 500) throw invalid("Ghi chú không được vượt quá 500 ký tự.");
        if (note != null && note.isEmpty()) note = null;
        PaymentMethod method = request.paymentMethod() == null ? PaymentMethod.COD : paymentMethod(request.paymentMethod());
        Map<Long, Integer> quantities = quantities(request.items());
        if (request.requestId() == null) throw invalid("Thiếu mã yêu cầu đặt hàng.");

        var buyer = users.lockBuyer(accountId);
        Customer customer = customers.findByUserId(buyer.getId()).orElseGet(() -> {
            Customer profile = new Customer();
            profile.setUserId(buyer.getId());
            profile.setFullName(buyer.getFullName());
            profile.setPhone(buyer.getPhone() == null || buyer.getPhone().isBlank() ? phone : buyer.getPhone());
            return customers.saveAndFlush(profile);
        });
        String invoice = UUID.nameUUIDFromBytes(("buyer:" + buyer.getId() + ":" + request.requestId())
                .getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
        String code = "ON-" + invoice.substring(0, 26);
        if (email == null && UserManagementService.isValidEmail(buyer.getEmail())) email = buyer.getEmail();
        return new PreparedCheckout(invoice, code, buyer.getId(), customer.getId(), name, phone, email,
                address, note, method, quantities);
    }

    StoreOrder findMatchingOrder(PreparedCheckout checkout) {
        StoreOrder order = orders.findByOrderCode(checkout.orderCode()).orElse(null);
        if (order != null && !(checkout.customerId().equals(order.getCustomerId())
                && order.getChannel() == OrderChannel.ONLINE && checkout.recipientName().equals(order.getRecipientName())
                && checkout.recipientPhone().equals(order.getRecipientPhone())
                && Objects.equals(checkout.recipientEmail(), order.getRecipientEmail())
                && checkout.shippingAddress().equals(order.getShippingAddress())
                && Objects.equals(checkout.note(), order.getNote()) && checkout.paymentMethod() == order.getPaymentMethod()
                && order.getItems().size() == checkout.quantities().size()
                && order.getItems().stream().allMatch(item -> checkout.quantities()
                        .getOrDefault(item.getVariantId(), 0) == item.getQuantity()))) {
            throw conflict("Mã yêu cầu đã dùng cho một đơn khác.");
        }
        return order;
    }

    StoreOrder emptyOrder(PreparedCheckout checkout) {
        StoreOrder order = new StoreOrder();
        order.setOrderCode(checkout.orderCode());
        order.setChannel(OrderChannel.ONLINE);
        order.setCustomerId(checkout.customerId());
        order.setRecipientName(checkout.recipientName());
        order.setRecipientPhone(checkout.recipientPhone());
        order.setRecipientEmail(checkout.recipientEmail());
        order.setShippingAddress(checkout.shippingAddress());
        order.setNote(checkout.note());
        order.setPaymentMethod(checkout.paymentMethod());
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(order.getCreatedAt());
        return order;
    }

    StoreOrder buildOrder(PreparedCheckout checkout) {
        StoreOrder order = emptyOrder(checkout);
        Long ownerId = null;
        boolean ownerResolved = false;
        for (var entry : checkout.quantities().entrySet()) {
            var variant = variants.findById(entry.getKey()).orElseThrow(() -> conflict("Biến thể không còn bán."));
            BigDecimal price = variant.onlinePrice();
            if (!variant.getProduct().isActive() || !products.hasOwner(variant.getProduct().getId())
                    || "POS".equals(variant.getProduct().getSalesChannel())
                    || price == null || price.signum() < 0) {
                throw conflict("Biến thể không còn bán.");
            }
            Long productOwner = variant.getProduct().getSellerId();
            if (ownerResolved && !java.util.Objects.equals(ownerId, productOwner)) {
                throw conflict("Mỗi đơn hàng chỉ được chứa sản phẩm của cùng một gian hàng.");
            }
            ownerId = productOwner;
            ownerResolved = true;
            addItem(order, variant.getId(), entry.getValue(), price, variant.getProduct().getBasePrice(),
                    variant.getProduct().getName(), variant.getSizeLabel());
        }
        order.setSellerId(ownerId);
        if (order.getTotalAmount().compareTo(MAX_TOTAL) > 0) throw invalid("Tổng tiền vượt giới hạn của một đơn hàng.");
        return order;
    }

    Long resolveLegacyCheckoutSeller(PreparedCheckout checkout) {
        var checkoutVariants = variants.findAllById(checkout.quantities().keySet());
        if (checkoutVariants.size() != checkout.quantities().size()) return null;

        var owners = checkoutVariants.stream()
                .map(variant -> variant.getProduct().getSellerId())
                .distinct()
                .toList();
        return owners.size() == 1 ? owners.get(0) : null;
    }

    static void addItem(StoreOrder order, Long variantId, int quantity, BigDecimal price, BigDecimal basePrice,
                        String name, String size) {
        StoreOrderItem item = new StoreOrderItem();
        item.setVariantId(variantId);
        item.setProductName(name);
        item.setSizeLabel(size);
        item.setUnitPrice(price);
        item.setBasePriceSnapshot(basePrice);
        item.setQuantity(quantity);
        order.addItem(item);
        BigDecimal total = order.getTotalAmount().add(price.multiply(BigDecimal.valueOf(quantity)));
        order.setTotalAmount(total);
        order.setSubtotalAmount(total);
    }

    void requireStock(StoreOrder order) {
        if (!hasStock(order)) throw conflict("Một sản phẩm trong đơn không đủ số lượng trong kho.");
    }

    StoreOrder savePaidCheckout(StoreOrder order, PreparedCheckout checkout) {
        // Preserve the payment record if stock changed while the buyer was at SePay.
        if (hasStock(order)) deductStock(order);
        return save(order, checkout);
    }

    private StoreOrder save(StoreOrder order, PreparedCheckout checkout) {
        StoreOrder saved = orders.save(order);
        carts.removePurchased(checkout.buyerId(), checkout.quantities());
        return saved;
    }

    private boolean hasStock(StoreOrder order) {
        var lines = orderedItems(order);
        for (var item : lines) variants.findByIdForUpdate(item.getVariantId());
        return lines.stream().allMatch(item -> inventory.getStock(item.getVariantId()) >= item.getQuantity());
    }

    private void deductStock(StoreOrder order) {
        for (var item : orderedItems(order)) {
            inventory.deductStock(item.getVariantId(), item.getQuantity(), "ORDER:" + order.getOrderCode());
        }
        order.markStockDeductedAtCheckout();
    }

    private static List<StoreOrderItem> orderedItems(StoreOrder order) {
        return order.getItems().stream().sorted(java.util.Comparator.comparing(StoreOrderItem::getVariantId)).toList();
    }

    private OrderResponse response(StoreOrder order) {
        return responses(List.of(order)).get(0);
    }

    private List<OrderResponse> responses(List<StoreOrder> placed) {
        var ids = placed.stream().flatMap(order -> order.getItems().stream())
                .map(StoreOrderItem::getVariantId).distinct().toList();
        var images = ids.isEmpty() ? Map.<Long, String>of() : variants.findImagesByVariantId(ids).stream()
                .collect(Collectors.toMap(ProductVariantRepository.VariantImage::getVariantId,
                        ProductVariantRepository.VariantImage::getImageUrl));
        var skus = ids.isEmpty() ? Map.<Long, String>of() : variants.findSkusByVariantIdIn(ids).stream()
                .collect(Collectors.toMap(ProductVariantRepository.VariantSku::getVariantId,
                        ProductVariantRepository.VariantSku::getSku));
        return placed.stream().map(order -> OrderService.toResponse(order, images, skus)).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> list(Long accountId) {
        var buyer = users.requireBuyer(accountId);
        return customers.findByUserId(buyer.getId())
                .map(customer -> responses(orders.findByCustomerIdAndChannelOrderByCreatedAtDescIdDesc(customer.getId(), OrderChannel.ONLINE)))
                .orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long accountId, Long id) {
        var buyer = users.requireBuyer(accountId);
        return customers.findByUserId(buyer.getId())
                .flatMap(customer -> orders.findByIdAndCustomerIdAndChannel(id, customer.getId(), OrderChannel.ONLINE))
                .map(this::response).orElseThrow(BuyerOrderService::missing);
    }

    @Transactional
    public OrderResponse cancel(Long accountId, Long id) {
        StoreOrder order = lockPending(accountId, id);
        requireUnpaid(order);
        if (order.wasStockDeductedAtCheckout()) {
            for (var item : orderedItems(order)) {
                inventory.addStock(item.getVariantId(), item.getQuantity(), "CANCEL:" + order.getOrderCode());
            }
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());
        return response(order);
    }

    @Transactional
    public PaymentResult payment(Long accountId, Long id, String value) {
        PaymentMethod method = paymentMethod(value);
        StoreOrder order = lockPending(accountId, id);
        requireUnpaid(order);
        if (method == PaymentMethod.TRANSFER && order.getPaymentMethod() != PaymentMethod.TRANSFER) {
            throw conflict("Hãy bắt đầu thanh toán SePay từ giỏ hàng.");
        }
        order.setPaymentMethod(method);
        order.setUpdatedAt(LocalDateTime.now());
        return new PaymentResult(order.getId(), method, order.paymentStatus());
    }

    private StoreOrder lockPending(Long accountId, Long id) {
        var buyer = users.lockBuyer(accountId);
        Long customerId = customers.findByUserId(buyer.getId()).map(Customer::getId).orElseThrow(BuyerOrderService::missing);
        StoreOrder order = orders.findByIdForUpdate(id)
                .filter(candidate -> customerId.equals(candidate.getCustomerId()) && candidate.getChannel() == OrderChannel.ONLINE)
                .orElseThrow(BuyerOrderService::missing);
        if (order.getStatus() != OrderStatus.PENDING) throw conflict("Đơn hàng không còn chờ xác nhận.");
        return order;
    }

    private static void requireUnpaid(StoreOrder order) {
        if (order.paid() || order.hasPendingPayment()) {
            throw conflict("Đơn đã thanh toán hoặc đang chờ kết quả từ cổng thanh toán.");
        }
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

    public record Request(UUID requestId, String recipientName, String recipientPhone, String recipientEmail, String shippingAddress,
                          String note, String paymentMethod, List<Line> items) {}
    record PreparedCheckout(String invoice, String orderCode, Long buyerId, Long customerId, String recipientName,
                            String recipientPhone, String recipientEmail, String shippingAddress, String note,
                            PaymentMethod paymentMethod, Map<Long, Integer> quantities) {}

    public record Line(Long variantId, JsonNode quantity) {}
    public record PaymentResult(Long orderId, PaymentMethod paymentMethod, String paymentStatus) {}
}
