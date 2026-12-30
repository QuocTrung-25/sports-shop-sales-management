package com.sportstore.order;

import java.security.Principal;
import java.time.LocalDate;
import java.util.Set;

import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import com.sportstore.common.PageRequestFactory;
import com.sportstore.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    public PageResponse<OrderResponse> list(Principal principal,
                                            @RequestParam(required = false, defaultValue = "ONLINE") String channel,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) Long customerId,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                            @RequestParam(required = false) String q,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "10") int size,
                                            @RequestParam(defaultValue = "createdAt") String sortBy,
                                            @RequestParam(defaultValue = "desc") String direction) {
        Pageable pageable = PageRequestFactory.create(page, size, sortBy, direction,
                "createdAt", Set.of("id", "createdAt", "orderCode", "totalAmount", "status"));
        return orders.searchSellerOrders(currentAccount(principal).getId(), channel, status,
                customerId, from, to, q, pageable);
    }

    @GetMapping("/{id}")
    public OrderResponse detail(@PathVariable Long id, Principal principal) {
        return orders.getStaffOrder(id, staffUsername(principal));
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
        return currentAccount(principal).getUsername();
    }

    private UserAccount currentAccount(Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return accounts.findByUsername(principal.getName()).filter(UserAccount::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }
}
