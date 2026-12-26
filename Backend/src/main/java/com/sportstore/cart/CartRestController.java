package com.sportstore.cart;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.cart.CartService.CartResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/cart")
public class CartRestController {
    private final CartService carts;

    public CartRestController(CartService carts) {
        this.carts = carts;
    }

    @GetMapping
    public CartResponse getCart(Principal principal,
                                @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return carts.get(requireSessionAccount(principal.getName(), expectedAccount));
    }

    @PostMapping("/items")
    public CartResponse addItem(Principal principal, @RequestBody AddItemRequest request,
                                @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return carts.add(requireSessionAccount(principal.getName(), expectedAccount), request.variantId(), request.quantity());
    }

    @PatchMapping("/items/{id}")
    public CartResponse updateItem(Principal principal, @PathVariable long id, @RequestBody UpdateItemRequest request,
                                   @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return carts.update(requireSessionAccount(principal.getName(), expectedAccount), id,
                request.quantity(), request.variantId(), request.selected());
    }

    @DeleteMapping("/items/{id}")
    public CartResponse removeItem(Principal principal, @PathVariable long id,
                                   @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return carts.remove(requireSessionAccount(principal.getName(), expectedAccount), id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> cartError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> cartConflict() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Giỏ hàng hoặc biến thể đã thay đổi. Vui lòng tải lại giỏ.");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    public record AddItemRequest(UUID variantId, JsonNode quantity) {}
    public record UpdateItemRequest(JsonNode quantity, UUID variantId, Boolean selected) {}
}
