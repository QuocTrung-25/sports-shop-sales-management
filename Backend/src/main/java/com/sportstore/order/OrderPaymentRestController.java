package com.sportstore.order;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import com.sportstore.order.OrderPaymentService.Payment;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class OrderPaymentRestController {
    private final OrderPaymentService payments;

    public OrderPaymentRestController(OrderPaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/seller/orders/{id}/collect-cod")
    public Payment collectCod(@PathVariable String id, Principal principal,
                              @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return payments.collectCod(requireSessionAccount(principal, expected), id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }
}
