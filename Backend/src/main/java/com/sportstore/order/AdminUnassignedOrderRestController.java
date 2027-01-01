package com.sportstore.order;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/orders/unassigned")
public class AdminUnassignedOrderRestController {
    private final OrderService orders;
    private final OrderPaymentService payments;

    public AdminUnassignedOrderRestController(OrderService orders, OrderPaymentService payments) {
        this.orders = orders;
        this.payments = payments;
    }

    @GetMapping
    public List<OrderResponse> list(@RequestParam(required = false) String status,
                                    @RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    @RequestParam(required = false) String q) {
        return orders.searchUnassignedOnlineOrders(status, from, to, q);
    }

    @PostMapping("/{id}/confirm")
    public OrderResponse confirm(@PathVariable Long id, Principal principal) {
        return orders.confirmUnassignedOnlineOrder(id, username(principal));
    }

    @PostMapping("/{id}/reject")
    public OrderResponse reject(@PathVariable Long id, Principal principal) {
        return orders.rejectUnassignedOnlineOrder(id, username(principal));
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable Long id, Principal principal) {
        return orders.cancelUnassignedOnlineOrder(id, username(principal));
    }

    @PostMapping("/{id}/complete")
    public OrderResponse complete(@PathVariable Long id, Principal principal) {
        return orders.completeUnassignedOnlineOrder(id, username(principal));
    }

    @PostMapping("/{id}/collect-cod")
    public OrderPaymentService.Payment collectCod(@PathVariable Long id, Principal principal) {
        return payments.collectUnassignedCod(id, username(principal));
    }

    private static String username(Principal principal) {
        return principal != null ? principal.getName() : null;
    }
}
