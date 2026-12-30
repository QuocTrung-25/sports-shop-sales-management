package com.sportstore.review;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    @EntityGraph(attributePaths = "reviewer")
    List<ProductReview> findByProductIdOrderByCreatedAtDescIdDesc(Long productId);
    List<ProductReview> findByOrderId(Long orderId);
    boolean existsByOrderIdAndProductId(Long orderId, Long productId);
}
