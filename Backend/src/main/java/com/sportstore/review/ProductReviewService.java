package com.sportstore.review;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.catalog.ProductVariantRepository;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.order.OrderRepository;
import com.sportstore.order.PurchaseOrder;
import com.sportstore.order.OrderItem;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductReviewService {
    private final ProductReviewRepository reviews;
    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final ProductVariantRepository variants;
    private final SportProductRepository products;
    private final UserManagementService users;

    ProductReviewService(ProductReviewRepository reviews, OrderRepository orders, CustomerRepository customers,
                         ProductVariantRepository variants, SportProductRepository products, UserManagementService users) {
        this.reviews = reviews;
        this.orders = orders;
        this.customers = customers;
        this.variants = variants;
        this.products = products;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<ReviewProduct> reviewProducts(String accountId, String orderId) {
        PurchaseOrder order = completedOrder(users.requireBuyer(accountId), orderId);
        Set<String> reviewed = reviews.findByOrderId(orderId).stream()
                .map(ProductReview::getProductId).collect(Collectors.toSet());
        return purchasedProducts(order).entrySet().stream()
                .map(entry -> new ReviewProduct(entry.getKey(), entry.getValue(), reviewed.contains(entry.getKey())))
                .toList();
    }

    @Transactional
    public ReviewResponse add(String accountId, String orderId, ReviewRequest request) {
        JsonNode rating = request.rating();
        if (rating == null || !rating.isIntegralNumber() || !rating.canConvertToInt()
                || rating.intValue() < 1 || rating.intValue() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chọn mức đánh giá từ 1 đến 5 sao.");
        }
        String comment = request.comment() == null ? "" : request.comment().strip();
        if (comment.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nhận xét tối đa 1.000 ký tự.");
        }
        UserAccount buyer = users.lockBuyer(accountId);
        PurchaseOrder order = completedOrder(buyer, orderId);
        if (request.productId() == null || !purchasedProducts(order).containsKey(request.productId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sản phẩm không có trong đơn hàng.");
        }
        if (reviews.existsByOrderIdAndProductId(orderId, request.productId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bạn đã đánh giá sản phẩm trong đơn này.");
        }
        return response(reviews.save(new ProductReview(orderId, request.productId(), buyer, rating.intValue(), comment)));
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> list(String productId) {
        if (products.findById(productId).filter(SportProduct::isActive).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm.");
        }
        return reviews.findByProductIdOrderByCreatedAtDescIdDesc(productId).stream()
                .map(ProductReviewService::response).toList();
    }

    private PurchaseOrder completedOrder(UserAccount buyer, String orderId) {
        PurchaseOrder order = customers.findByUserId(buyer.getId())
                .flatMap(customer -> orders.findByIdAndCustomerIdAndChannel(orderId, customer.getId(), "ONLINE"))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        if (!"COMPLETED".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bạn chỉ có thể đánh giá đơn đã hoàn tất.");
        }
        return order;
    }

    private Map<String, String> purchasedProducts(PurchaseOrder order) {
        Map<String, String> productIds = new LinkedHashMap<>();
        List<String> variantIds = order.getItems().stream().map(OrderItem::getVariantId).distinct().toList();
        for (var variant : variants.findAllById(variantIds)) {
            productIds.put(variant.getId(), variant.getProduct().getId());
        }
        Map<String, String> purchased = new LinkedHashMap<>();
        for (var item : order.getItems()) {
            String productId = productIds.get(item.getVariantId());
            if (productId != null) purchased.putIfAbsent(productId, item.getProductName());
        }
        return purchased;
    }

    private static ReviewResponse response(ProductReview review) {
        return new ReviewResponse(review.getId(), review.getUsername(), review.getRating(), review.getComment(), review.getCreatedAt());
    }

    public record ReviewRequest(String productId, JsonNode rating, String comment) {}
    public record ReviewProduct(String productId, String productName, boolean reviewed) {}
    public record ReviewResponse(Long id, String accountId, int rating, String comment, Instant createdAt) {}
}
