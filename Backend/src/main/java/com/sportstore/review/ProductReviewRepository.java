package com.sportstore.review;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    @EntityGraph(attributePaths = "reviewer")
    List<ProductReview> findByProductIdOrderByCreatedAtDescIdDesc(String productId);
    List<ProductReview> findByOrderId(String orderId);
    boolean existsByOrderIdAndProductId(String orderId, String productId);
}
