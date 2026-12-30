package com.sportstore.order;

import java.time.LocalDate;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.http.ProblemDetail;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderRestController {

    private final OrderService orderService;
    private final BuyerOrderService buyerOrders;

    public OrderRestController(OrderService orderService, BuyerOrderService buyerOrders) {
        this.orderService = orderService;
        this.buyerOrders = buyerOrders;
    }

    @GetMapping
    public List<OrderResponse> search(@RequestParam(required = false) String channel,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) Long customerId,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(required = false) String q,
                                      Authentication authentication) {
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ quản trị viên được xem toàn bộ đơn hàng.");
        }
        return orderService.searchOrders(channel, status, customerId, from, to, q);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id, Authentication authentication,
                             @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        if (authentication.getAuthorities().stream().anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority()))) {
            return buyerOrders.get(requireSessionAccount(authentication, expectedAccount), id);
        }
        if (authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            return orderService.getOrder(id);
        }
        return orderService.getStaffOrder(id, authentication.getName());
    }

    @GetMapping("/me")
    public List<OrderResponse> myOrders(Authentication authentication,
                                        @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return buyerOrders.list(requireSessionAccount(authentication, expectedAccount));
    }

    @PostMapping
    public ResponseEntity<OrderResponse> place(@RequestBody BuyerOrderService.Request request,
                                                Authentication authentication,
                                                @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        Long accountId = requireSessionAccount(authentication, expectedAccount);
        return ResponseEntity.status(HttpStatus.CREATED).body(buyerOrders.place(accountId, request));
    }

    @PatchMapping("/{id}/cancel")
    public OrderResponse cancelBuyer(@PathVariable Long id, Authentication authentication,
                                     @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return buyerOrders.cancel(requireSessionAccount(authentication, expectedAccount), id);
    }

    @PostMapping("/{id}/payments")
    public BuyerOrderService.PaymentResult payment(@PathVariable Long id, @RequestBody PaymentRequest request,
                                                     Authentication authentication) {
        return buyerOrders.payment(requireSessionAccount(authentication, null), id, request.method());
    }

    public record PaymentRequest(String method) {}

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> buyerError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    @PostMapping("/pos")
    public ResponseEntity<OrderResponse> checkoutPos(
            @RequestBody PosOrderRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createPosOrder(request, authentication.getName(), idempotencyKey));
    }

    @PostMapping("/{id}/confirm")
    public OrderResponse confirm(@PathVariable Long id, Authentication authentication) {
        return orderService.confirmOnlineOrder(id, authentication.getName());
    }

    @PostMapping("/{id}/reject")
    public OrderResponse reject(@PathVariable Long id, Authentication authentication) {
        return orderService.rejectOnlineOrder(id, authentication.getName());
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable Long id, Authentication authentication) {
        return orderService.cancelConfirmedOrder(id, authentication.getName());
    }

    @PostMapping("/{id}/complete")
    public OrderResponse complete(@PathVariable Long id, Authentication authentication) {
        return orderService.completeOnlineOrder(id, authentication.getName());
    }
}
