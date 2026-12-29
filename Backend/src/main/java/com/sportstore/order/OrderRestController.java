package com.sportstore.order;

import static com.sportstore.user.UserManagementService.EXPECTED_ACCOUNT_HEADER;
import static com.sportstore.user.UserManagementService.requireSessionAccount;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

import com.sportstore.order.OrderService.OnlineOrderRequest;
import com.sportstore.order.OrderService.OrderDetail;
import com.sportstore.order.OrderService.OrderSummary;
import com.sportstore.order.OrderService.PaymentResult;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/orders")
public class OrderRestController {
    private final OrderService orders;

    public OrderRestController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(@RequestBody OnlineOrderRequest request, Principal principal,
                                                    @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        PurchaseOrder order = orders.placeOnlineOrder(requireSessionAccount(principal, expectedAccount), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new OrderResponse(order.getId(), order.getOrderCode(), order.getChannel(),
                        order.getStatus(), order.getTotalAmount(), order.getPaymentMethod(), order.paymentStatus()));
    }

    @GetMapping("/me")
    public List<OrderSummary> getMyOrders(Principal principal,
                                           @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return orders.getBuyerOrders(requireSessionAccount(principal, expectedAccount));
    }

    @GetMapping("/{id}")
    public OrderDetail getMyOrder(@PathVariable String id, Principal principal,
                                  @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return orders.getBuyerOrder(requireSessionAccount(principal, expectedAccount), id);
    }

    @PatchMapping("/{id}/cancel")
    public OrderSummary cancelMyOrder(@PathVariable String id, Principal principal,
                                      @RequestHeader(name = EXPECTED_ACCOUNT_HEADER, required = false) String expectedAccount) {
        return orders.cancelBuyerOrder(requireSessionAccount(principal, expectedAccount), id);
    }

    @PostMapping("/{id}/payments")
    public PaymentResult simulatePayment(@PathVariable String id, @RequestBody PaymentRequest request,
                                         Principal principal) {
        return orders.setBuyerPayment(requireSessionAccount(principal, null), id, request.method());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> orderError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> orderConflict() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Thông tin hồ sơ hoặc giỏ hàng đã thay đổi. Vui lòng kiểm tra lại.");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    public record OrderResponse(String id, String orderCode, String channel, String status, BigDecimal totalAmount,
                                String paymentMethod, String paymentStatus) {}
    public record PaymentRequest(String method) {}
}
