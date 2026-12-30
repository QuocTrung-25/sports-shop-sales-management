package com.sportstore.order;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.customer.CustomerRepository;
import com.sportstore.order.SepaySandboxClient.QrPaymentMethod;
import com.sportstore.user.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
class SepayPaymentService {
    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final UserManagementService users;
    private final SepaySandboxClient gateway;
    private final SepayOrderCheckoutService checkouts;
    private final TransactionTemplate transaction;

    SepayPaymentService(OrderRepository orders, CustomerRepository customers, UserManagementService users,
                        SepaySandboxClient gateway, SepayOrderCheckoutService checkouts, TransactionTemplate transaction) {
        this.orders = orders;
        this.customers = customers;
        this.users = users;
        this.gateway = gateway;
        this.checkouts = checkouts;
        this.transaction = transaction;
    }

    Payment start(Long accountId, Long id, QrPaymentMethod paymentMethod) {
        check(accountId, id);
        return transaction.execute(status -> {
            StoreOrder order = buyerOrder(accountId, id);
            if (order.paid()) return payment(order);
            if (!payable(order)) throw conflict("Đơn này không thể thanh toán qua SePay.");

            String invoice = order.sepayInvoice();
            if (invoice == null) invoice = UUID.randomUUID().toString().replace("-", "");
            var checkout = gateway.checkout(invoice, order.getOrderCode(), amount(order.getTotalAmount()), paymentMethod);
            order.setSepayInvoice(invoice);
            return new Payment(order.paymentStatus(), checkout);
        });
    }

    Payment check(Long accountId, Long id) {
        Entry entry = transaction.execute(status -> {
            StoreOrder order = buyerOrder(accountId, id);
            return new Entry(order.sepayInvoice(), payment(order));
        });
        if (entry.payment().paymentStatus() == OrderPaymentStatus.PAID) return entry.payment();
        if (entry.invoice() == null) return entry.payment();
        JsonNode remoteOrder = gateway.query(entry.invoice());
        if (remoteOrder == null) return entry.payment();

        return transaction.execute(status -> {
            StoreOrder order = buyerOrder(accountId, id);
            if (order.paid() || !entry.invoice().equals(order.sepayInvoice())) return payment(order);
            verifyOrder(order.sepayInvoice(), order.getTotalAmount(), remoteOrder);
            switch (remoteOrder.path("order_status").asText()) {
                case "CANCELLED" -> order.setSepayInvoice(null);
                case "CAPTURED" -> confirmPayment(order, approvedPayment(remoteOrder));
                default -> { }
            }
            return payment(order);
        });
    }

    @Transactional
    public void notify(String secret, JsonNode body) {
        gateway.authenticateIpn(secret);
        if (!"ORDER_PAID".equals(body.path("notification_type").asText())) return;
        JsonNode remoteOrder = body.path("order");
        String invoice = remoteOrder.path("order_invoice_number").asText();
        if (checkouts.handleNotification(invoice, remoteOrder, body.path("transaction"))) return;
        StoreOrder order = orders.lockBySepayInvoice(invoice).orElseThrow(SepayPaymentService::missing);
        verifyCaptured(invoice, order.getTotalAmount(), remoteOrder);
        if (!order.paid()) confirmPayment(order, body.path("transaction"));
    }

    @Transactional(readOnly = true)
    public URI browserReturn(String invoice, String result) {
        if (checkouts.exists(invoice)) return gateway.shopCart(invoice, result);
        StoreOrder order = orders.findBySepayInvoice(invoice).orElse(null);
        // The browser return only navigates. IPN or the authenticated query API verifies payment.
        if (order != null && order.getChannel() == OrderChannel.POS) {
            return gateway.shopSellerOrders(order.getId(), result);
        }
        return gateway.shopOrders(order == null ? null : order.getId(), result);
    }

    private StoreOrder buyerOrder(Long accountId, Long id) {
        var buyer = users.requireBuyer(accountId);
        return customers.findByUserId(buyer.getId()).flatMap(customer -> orders.lockOnlineOrder(id, customer.getId()))
                .orElseThrow(SepayPaymentService::missing);
    }

    static void verifyOrder(String invoice, BigDecimal total, JsonNode remoteOrder) {
        if (!invoice.equals(remoteOrder.path("order_invoice_number").asText())
                || !matchesAmount(total, remoteOrder.path("order_amount"), remoteOrder.path("order_currency"))) {
            throw conflict("Mã hóa đơn hoặc số tiền SePay không khớp đơn hàng.");
        }
    }

    static void verifyCaptured(String invoice, BigDecimal total, JsonNode remoteOrder) {
        verifyOrder(invoice, total, remoteOrder);
        if (!"CAPTURED".equals(remoteOrder.path("order_status").asText())) {
            throw conflict("SePay chưa xác nhận thanh toán cho đơn này.");
        }
    }

    static JsonNode approvedPayment(JsonNode remoteOrder) {
        for (JsonNode candidate : remoteOrder.path("transactions")) {
            if (isApprovedPayment(candidate)) return candidate;
        }
        throw conflict("SePay chưa trả về giao dịch thanh toán hợp lệ cho đơn này.");
    }

    void confirmStaffTransfer(StoreOrder order, JsonNode candidate) {
        confirmPayment(order, candidate);
    }

    private void confirmPayment(StoreOrder order, JsonNode candidate) {
        if (!payable(order)) throw conflict("Đơn này không thể thanh toán qua SePay.");
        order.markPaidBySepay(verifiedTransaction(order.getTotalAmount(), candidate));
        if (order.getChannel() == OrderChannel.POS) {
            order.setStatus(OrderStatus.COMPLETED);
            order.setUpdatedAt(LocalDateTime.now());
            if (order.getCustomerId() != null) {
                customers.findByIdForUpdate(order.getCustomerId()).ifPresent(customer -> {
                    BigDecimal current = customer.getTotalSpent() == null ? BigDecimal.ZERO : customer.getTotalSpent();
                    customer.setTotalSpent(current.add(order.getTotalAmount()));
                    customers.save(customer);
                });
            }
        }
    }

    static String verifiedTransaction(BigDecimal total, JsonNode candidate) {
        String transactionId = candidate.path("id").asText();
        if (!isApprovedPayment(candidate)
                || !matchesAmount(total, candidate.path("transaction_amount"), candidate.path("transaction_currency"))
                || transactionId.isBlank() || transactionId.length() > 80) {
            throw conflict("Giao dịch SePay không khớp đơn hàng.");
        }
        return transactionId;
    }

    private static boolean isApprovedPayment(JsonNode candidate) {
        return "PAYMENT".equals(candidate.path("transaction_type").asText())
                && "APPROVED".equals(candidate.path("transaction_status").asText());
    }

    private static boolean matchesAmount(BigDecimal total, JsonNode amount, JsonNode currency) {
        try {
            return "VND".equals(currency.asText())
                    && total.compareTo(new BigDecimal(amount.asText())) == 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    static long amount(BigDecimal total) {
        try {
            long value = total.longValueExact();
            if (value > 0) return value;
        } catch (ArithmeticException exception) {
            throw invalidAmount();
        }
        throw invalidAmount();
    }

    private static boolean payable(StoreOrder order) {
        return order.getPaymentMethod() == PaymentMethod.TRANSFER
                && ((order.getChannel() == OrderChannel.ONLINE
                     && (order.getStatus() == OrderStatus.PENDING || order.getStatus() == OrderStatus.CONFIRMED))
                    || (order.getChannel() == OrderChannel.POS && order.getStatus() == OrderStatus.CONFIRMED));
    }

    private static Payment payment(StoreOrder order) {
        return new Payment(order.paymentStatus(), null);
    }

    private static ResponseStatusException invalidAmount() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số tiền SePay phải là số đồng nguyên dương.");
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng.");
    }

    private static ResponseStatusException conflict(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }

    record Payment(OrderPaymentStatus paymentStatus, SepaySandboxClient.Checkout checkout) {}

    private record Entry(String invoice, Payment payment) {}
}
