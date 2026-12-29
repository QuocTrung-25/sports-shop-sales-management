package com.sportstore.order;

import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import java.util.List;

import com.sportstore.order.OrderService.OrderSummary;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/seller/orders")
public class SellerOnlineOrderRestController {
    private final OrderService orders;
    private final UserAccountRepository accounts;

    public SellerOnlineOrderRestController(OrderService orders, UserAccountRepository accounts) {
        this.orders = orders;
        this.accounts = accounts;
    }

    @GetMapping
    public List<OrderSummary> list() {
        return orders.getStaffOnlineOrders();
    }

    @PostMapping("/{id}/confirm")
    public OrderSummary confirm(@PathVariable String id, Principal principal) {
        return orders.confirmStaffOrder(id, staffId(principal));
    }

    @PostMapping("/{id}/complete")
    public OrderSummary complete(@PathVariable String id, Principal principal) {
        return orders.completeStaffOrder(id, staffId(principal));
    }

    private String staffId(Principal principal) {
        return accounts.findById(requireSessionAccount(principal, null)).filter(UserAccount::isEnabled).map(UserAccount::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }
}
