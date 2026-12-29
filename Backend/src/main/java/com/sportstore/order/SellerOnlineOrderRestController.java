package com.sportstore.order;

import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import java.util.List;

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
    public List<OrderResponse> list() {
        return orders.searchOrders("ONLINE", null, null, null, null, null);
    }

    @PostMapping("/{id}/confirm")
    public OrderResponse confirm(@PathVariable Long id, Principal principal) {
        return orders.confirmOnlineOrder(id, staffUsername(principal));
    }

    @PostMapping("/{id}/complete")
    public OrderResponse complete(@PathVariable Long id, Principal principal) {
        return orders.completeOnlineOrder(id, staffUsername(principal));
    }

    private String staffUsername(Principal principal) {
        return accounts.findById(requireSessionAccount(principal, null)).filter(UserAccount::isEnabled).map(UserAccount::getUsername)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }
}
