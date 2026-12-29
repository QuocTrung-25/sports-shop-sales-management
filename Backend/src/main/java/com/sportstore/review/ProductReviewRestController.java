package com.sportstore.review;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import java.util.List;

import com.sportstore.review.ProductReviewService.ReviewProduct;
import com.sportstore.review.ProductReviewService.ReviewRequest;
import com.sportstore.review.ProductReviewService.ReviewResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ProductReviewRestController {
    private final ProductReviewService reviews;

    public ProductReviewRestController(ProductReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/products/{id}/reviews")
    public List<ReviewResponse> productReviews(@PathVariable String id) {
        return reviews.list(id);
    }

    @GetMapping("/orders/{id}/review-products")
    public List<ReviewProduct> reviewProducts(@PathVariable String id, Principal principal,
                                             @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return reviews.reviewProducts(requireSessionAccount(principal, expectedAccount), id);
    }

    @PostMapping("/orders/{id}/reviews")
    public ResponseEntity<ReviewResponse> add(@PathVariable String id, Principal principal,
                                              @RequestBody ReviewRequest request,
                                              @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviews.add(requireSessionAccount(principal, expectedAccount), id, request));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> reviewError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }
}
