package com.sportstore.order;

import java.security.Principal;
import com.sportstore.order.OrderPaymentService.Payment;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class OrderPaymentRestController {
    private final OrderPaymentService payments;
    private final UserAccountRepository accounts;

    public OrderPaymentRestController(OrderPaymentService payments, UserAccountRepository accounts) {
        this.payments = payments;
        this.accounts = accounts;
    }

    @PostMapping("/seller/orders/{id}/collect-cod")
    public Payment collectCod(@PathVariable Long id, Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long accountId = accounts.findByUsername(principal.getName()).filter(UserAccount::isEnabled)
                .map(UserAccount::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        return payments.collectCod(accountId, id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }
}
