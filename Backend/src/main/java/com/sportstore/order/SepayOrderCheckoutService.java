package com.sportstore.order;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstore.order.BuyerOrderService.Request;
import com.sportstore.order.BuyerOrderService.PreparedCheckout;
import com.sportstore.order.SepaySandboxClient.Checkout;
import com.sportstore.order.SepaySandboxClient.QrPaymentMethod;
import com.sportstore.user.UserAccountRepository;
import com.sportstore.user.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
class SepayOrderCheckoutService {
    private final SepayCheckoutRepository sessions;
    private final OrderRepository orders;
    private final BuyerOrderService orderService;
    private final UserAccountRepository accounts;
    private final UserManagementService users;
    private final SepaySandboxClient gateway;
    private final ObjectMapper json;
    private final TransactionTemplate transaction;

    SepayOrderCheckoutService(SepayCheckoutRepository sessions, OrderRepository orders, BuyerOrderService orderService,
                              UserAccountRepository accounts,
                              UserManagementService users, SepaySandboxClient gateway,
                              ObjectMapper json, TransactionTemplate transaction) {
        this.sessions = sessions;
        this.orders = orders;
        this.orderService = orderService;
        this.accounts = accounts;
        this.users = users;
        this.gateway = gateway;
        this.json = json;
        this.transaction = transaction;
    }

    @Transactional
    public Result start(Long accountId, Request request, QrPaymentMethod method) {
        if (request == null || !"TRANSFER".equals(request.paymentMethod()) || method == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chọn phương thức chuyển khoản SePay.");
        }
        PreparedCheckout prepared = orderService.prepareCheckout(accountId, request);
        String invoice = prepared.invoice();
        StoreOrder existing = orderService.findMatchingOrder(prepared);
        if (existing != null) {
            if (existing.paid()) return paid(invoice, existing);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hãy thanh toán đơn đã tạo từ trang Đơn hàng của tôi.");
        }
        SepayCheckoutSession session = sessions.findById(invoice).orElse(null);
        if (session != null) {
            Snapshot snapshot = snapshot(session);
            if (!snapshot.prepared().equals(prepared) || snapshot.method() != method) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã yêu cầu đã dùng cho một phiên thanh toán khác.");
            }
            return awaiting(invoice, checkout(session, snapshot));
        }

        StoreOrder draft = orderService.buildOrder(prepared);
        orderService.requireStock(draft);
        List<Line> lines = draft.getItems().stream().map(item -> new Line(item.getVariantId(), item.getQuantity(),
                item.getUnitPrice(), item.getBasePriceSnapshot(), item.getProductName(), item.getSizeLabel())).toList();
        Snapshot snapshot = new Snapshot(prepared, draft.getOrderCode(), method, lines,
                new SellerAssignment(draft.getSellerId()));
        session = new SepayCheckoutSession(invoice, prepared.buyerId(), draft.getTotalAmount(), serialize(snapshot));
        Checkout checkout = checkout(session, snapshot);
        sessions.save(session);
        return awaiting(invoice, checkout);
    }

    public Result check(Long accountId, String invoice) {
        Long buyerId = users.requireBuyer(accountId).getId();
        SepayCheckoutSession session = sessions.findById(invoice)
                .filter(candidate -> candidate.buyerId().equals(buyerId)).orElseThrow(SepayOrderCheckoutService::missing);
        var existing = orders.findBySepayInvoice(invoice).orElse(null);
        if (existing != null) return paid(invoice, existing);

        JsonNode remoteOrder = gateway.query(invoice);
        if (remoteOrder == null) return awaiting(invoice, null);
        SepayPaymentService.verifyOrder(invoice, session.totalAmount(), remoteOrder);
        String status = remoteOrder.path("order_status").asText();
        if ("CAPTURED".equals(status)) {
            JsonNode payment = SepayPaymentService.approvedPayment(remoteOrder);
            return transaction.execute(state -> paid(invoice, createPaidOrder(session, payment)));
        }
        if ("CANCELLED".equals(status)) return new Result(invoice, "CANCELLED", null, null);
        return awaiting(invoice, null);
    }

    boolean handleNotification(String invoice, JsonNode remoteOrder, JsonNode payment) {
        SepayCheckoutSession session = sessions.findById(invoice).orElse(null);
        if (session == null) return false;
        SepayPaymentService.verifyCaptured(invoice, session.totalAmount(), remoteOrder);
        createPaidOrder(session, payment);
        return true;
    }

    boolean exists(String invoice) {
        return sessions.existsById(invoice);
    }

    private StoreOrder createPaidOrder(SepayCheckoutSession session, JsonNode payment) {
        String transactionId = SepayPaymentService.verifiedTransaction(session.totalAmount(), payment);
        Snapshot snapshot = snapshot(session);
        PreparedCheckout prepared = snapshot.prepared();
        // Lock in the same order as normal cart writes and order placement.
        accounts.lockById(session.buyerId()).orElseThrow(SepayOrderCheckoutService::missing);
        var existing = orders.findByOrderCode(prepared.orderCode()).orElse(null);
        if (existing != null) {
            if (existing.paid() && session.invoice().equals(existing.sepayInvoice())) return existing;
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã phiên SePay đã gắn với một đơn khác.");
        }
        StoreOrder order = orderService.emptyOrder(prepared);
        SellerAssignment assignment = snapshot.sellerAssignment();
        // A missing assignment denotes a legacy session; a recorded null seller belongs to the store.
        order.setSellerId(assignment == null ? orderService.resolveLegacyCheckoutSeller(prepared) : assignment.sellerId());
        for (Line line : snapshot.lines()) {
            BuyerOrderService.addItem(order, line.variantId(), line.quantity(), line.unitPrice(),
                    line.basePriceSnapshot(), line.productName(), line.sizeLabel());
        }
        order.setSepayInvoice(session.invoice());
        order.markPaidBySepay(transactionId);
        return orderService.savePaidCheckout(order, prepared);
    }

    private Checkout checkout(SepayCheckoutSession session, Snapshot snapshot) {
        return gateway.checkout(session.invoice(), snapshot.orderCode(),
                SepayPaymentService.amount(session.totalAmount()), snapshot.method());
    }

    private String serialize(Snapshot snapshot) {
        try {
            return json.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not write the SePay checkout snapshot", exception);
        }
    }

    private Snapshot snapshot(SepayCheckoutSession session) {
        try {
            return json.readValue(session.snapshot(), Snapshot.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not read the SePay checkout snapshot", exception);
        }
    }

    private static Result paid(String invoice, StoreOrder order) {
        return new Result(invoice, "PAID", order.getId(), null);
    }

    private static Result awaiting(String invoice, Checkout checkout) {
        return new Result(invoice, "UNPAID", null, checkout);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phiên thanh toán.");
    }

    record Result(String checkoutId, String paymentStatus, Long orderId, Checkout checkout) {}
    record Snapshot(PreparedCheckout prepared, String orderCode, QrPaymentMethod method, List<Line> lines,
                    SellerAssignment sellerAssignment) {}
    record SellerAssignment(Long sellerId) {}
    record Line(Long variantId, int quantity, BigDecimal unitPrice, BigDecimal basePriceSnapshot,
                String productName, String sizeLabel) {}
}
