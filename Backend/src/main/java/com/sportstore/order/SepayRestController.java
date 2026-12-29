package com.sportstore.order;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.security.Principal;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.order.OrderService.OnlineOrderRequest;
import com.sportstore.order.SepayPaymentService.Payment;
import com.sportstore.order.SepaySandboxClient.QrPaymentMethod;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class SepayRestController {
    private final SepayPaymentService payments;
    private final SepayOrderCheckoutService checkouts;

    public SepayRestController(SepayPaymentService payments, SepayOrderCheckoutService checkouts) {
        this.payments = payments;
        this.checkouts = checkouts;
    }

    @PostMapping("/payments/sepay/checkouts")
    public SepayOrderCheckoutService.Result startCheckout(@RequestBody StartCheckoutRequest request, Principal principal,
                         @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return checkouts.start(requireSessionAccount(principal, expected), request.order(), request.paymentMethod());
    }

    @PostMapping("/payments/sepay/checkouts/{invoice}/check")
    public SepayOrderCheckoutService.Result checkCheckout(@PathVariable String invoice, Principal principal,
                         @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return checkouts.check(requireSessionAccount(principal, expected), invoice);
    }

    @PostMapping("/orders/{id}/payments/sepay")
    public Payment start(@PathVariable String id, Principal principal,
                         @RequestBody(required = false) CheckoutRequest request,
                         @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        QrPaymentMethod method = request == null || request.paymentMethod() == null
                ? QrPaymentMethod.BANK_TRANSFER : request.paymentMethod();
        return payments.start(requireSessionAccount(principal, expected), id, method);
    }

    @PostMapping("/orders/{id}/payments/sepay/check")
    public Payment check(@PathVariable String id, Principal principal,
                         @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expected) {
        return payments.check(requireSessionAccount(principal, expected), id);
    }

    @PostMapping("/payments/sepay/ipn")
    public Map<String, Boolean> notify(@RequestHeader(name = "X-Secret-Key", required = false) String secret,
                                       @RequestBody JsonNode body) {
        payments.notify(secret, body);
        return Map.of("success", true);
    }

    @GetMapping("/payments/sepay/return")
    public ResponseEntity<Void> browserReturn(@RequestParam String invoice, @RequestParam String result) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(payments.browserReturn(invoice, result)).build();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    record CheckoutRequest(QrPaymentMethod paymentMethod) {}
    record StartCheckoutRequest(OnlineOrderRequest order, QrPaymentMethod paymentMethod) {}
}
