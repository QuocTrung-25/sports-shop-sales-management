package com.sportstore.order;

import java.time.LocalDate;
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

    public OrderRestController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<OrderResponse> search(@RequestParam(required = false) String channel,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) Long customerId,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(required = false) String q) {
        return orderService.searchOrders(channel, status, customerId, from, to, q);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        return admin ? orderService.getOrder(id) : orderService.getStaffOrder(id, authentication.getName());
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
