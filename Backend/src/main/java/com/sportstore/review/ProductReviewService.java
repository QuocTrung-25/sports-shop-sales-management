package com.sportstore.review;

import java.time.Instant;

import com.sportstore.order.OrderStatus;

import com.sportstore.order.OrderChannel;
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
import com.sportstore.order.StoreOrder;
import com.sportstore.order.StoreOrderItem;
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
    public List<ReviewProduct> reviewProducts(Long accountId, Long orderId) {
        StoreOrder order = completedOrder(users.requireBuyer(accountId), orderId);
        Set<Long> reviewed = reviews.findByOrderId(orderId).stream()
                .map(ProductReview::getProductId).collect(Collectors.toSet());
        return purchasedProducts(order).entrySet().stream()
                .map(entry -> new ReviewProduct(entry.getKey(), entry.getValue(), reviewed.contains(entry.getKey())))
                .toList();
    }

    @Transactional
    public ReviewResponse add(Long accountId, Long orderId, ReviewRequest request) {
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
        StoreOrder order = completedOrder(buyer, orderId);
        if (request.productId() == null || !purchasedProducts(order).containsKey(request.productId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sản phẩm không có trong đơn hàng.");
        }
        if (reviews.existsByOrderIdAndProductId(orderId, request.productId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bạn đã đánh giá sản phẩm trong đơn này.");
        }
        return response(reviews.save(new ProductReview(orderId, request.productId(), buyer, rating.intValue(), comment)));
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> list(Long productId) {
        if (products.findByIdWithOwner(productId).filter(SportProduct::isActive).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm.");
        }
        return reviews.findByProductIdOrderByCreatedAtDescIdDesc(productId).stream()
                .map(ProductReviewService::response).toList();
    }

    private StoreOrder completedOrder(UserAccount buyer, Long orderId) {
        StoreOrder order = customers.findByUserId(buyer.getId())
                .flatMap(customer -> orders.findByIdAndCustomerIdAndChannel(orderId, customer.getId(), OrderChannel.ONLINE))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bạn chỉ có thể đánh giá đơn đã hoàn tất.");
        }
        return order;
    }

    private Map<Long, String> purchasedProducts(StoreOrder order) {
        Map<Long, Long> productIds = new LinkedHashMap<>();
        List<Long> variantIds = order.getItems().stream().map(StoreOrderItem::getVariantId).distinct().toList();
        for (var variant : variants.findAllById(variantIds)) {
            productIds.put(variant.getId(), variant.getProduct().getId());
        }
        Map<Long, String> purchased = new LinkedHashMap<>();
        for (var item : order.getItems()) {
            Long productId = productIds.get(item.getVariantId());
            if (productId != null) purchased.putIfAbsent(productId, item.getProductName());
        }
        return purchased;
    }

    private static ReviewResponse response(ProductReview review) {
        return new ReviewResponse(review.getId(), review.getUsername(), review.getRating(), review.getComment(), review.getCreatedAt());
    }

    public record ReviewRequest(Long productId, JsonNode rating, String comment) {}
    public record ReviewProduct(Long productId, String productName, boolean reviewed) {}
    public record ReviewResponse(Long id, String username, int rating, String comment, Instant createdAt) {}
}
