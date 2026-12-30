package com.sportstore.order;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderPaymentService {
    private static final Set<String> STAFF_ROLES = Set.of("ROLE_SELLER", "ROLE_ADMIN");

    private final OrderRepository orders;
    private final UserAccountRepository accounts;
    private final SepaySandboxClient gateway;
    private final SepayPaymentService sepayPayments;

    public OrderPaymentService(OrderRepository orders, UserAccountRepository accounts,
                               SepaySandboxClient gateway, SepayPaymentService sepayPayments) {
        this.orders = orders;
        this.accounts = accounts;
        this.gateway = gateway;
        this.sepayPayments = sepayPayments;
    }

    @Transactional
    public Payment collectCod(Long accountId, Long id) {
        UserAccount staff = requireStaff(accountId);
        StoreOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        requireOwnedByStaff(order, staff);
        if (!(order.getChannel() == OrderChannel.ONLINE && order.getStatus() == OrderStatus.CONFIRMED
                && order.getPaymentMethod() == PaymentMethod.COD)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ xác nhận thu tiền cho đơn COD đã được xác nhận.");
        }
        if (order.paid()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn COD này đã được ghi nhận thanh toán.");
        }
        order.markPaidByStaff(staff.getId());
        return payment(order);
    }

    @Transactional
    public Payment startPosTransfer(Long accountId, Long id, SepaySandboxClient.QrPaymentMethod method) {
        UserAccount staff = requireStaff(accountId);
        StoreOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        requireOwnedByStaff(order, staff);
        if (order.getChannel() != OrderChannel.POS || order.getPaymentMethod() != PaymentMethod.TRANSFER
                || order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ tạo thanh toán chuyển khoản cho hóa đơn POS đang chờ thanh toán.");
        }
        if (order.paid()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Đơn hàng đã thanh toán.");

        String invoice = order.sepayInvoice();
        if (invoice == null) invoice = UUID.randomUUID().toString().replace("-", "");
        var checkout = gateway.checkout(invoice, order.getOrderCode(),
                SepayPaymentService.amount(order.getTotalAmount()),
                method == null ? SepaySandboxClient.QrPaymentMethod.BANK_TRANSFER : method);
        order.setSepayInvoice(invoice);
        orders.save(order);
        return payment(order, checkout);
    }

    @Transactional
    public Payment checkTransfer(Long accountId, Long id) {
        UserAccount staff = requireStaff(accountId);
        StoreOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng."));
        requireOwnedByStaff(order, staff);
        if (order.getPaymentMethod() != PaymentMethod.TRANSFER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ kiểm tra được giao dịch chuyển khoản của đơn đang xử lý.");
        }
        if (order.paid()) return payment(order);
        if ((order.getChannel() == OrderChannel.POS && order.getStatus() != OrderStatus.CONFIRMED)
                || (order.getChannel() == OrderChannel.ONLINE && order.getStatus() != OrderStatus.PENDING
                    && order.getStatus() != OrderStatus.CONFIRMED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ kiểm tra được giao dịch chuyển khoản của đơn đang xử lý.");
        }
        String invoice = order.sepayInvoice();
        if (invoice == null) return payment(order);

        JsonNode remoteOrder = gateway.query(invoice);
        if (remoteOrder == null) return payment(order);
        SepayPaymentService.verifyOrder(invoice, order.getTotalAmount(), remoteOrder);
        String remoteStatus = remoteOrder.path("order_status").asText();
        if ("CANCELLED".equals(remoteStatus)) {
            order.setSepayInvoice(null);
            order.setUpdatedAt(LocalDateTime.now());
            return payment(order);
        }
        if ("CAPTURED".equals(remoteStatus)) {
            sepayPayments.confirmStaffTransfer(order, SepayPaymentService.approvedPayment(remoteOrder));
            orders.save(order);
        }
        return payment(order);
    }

    private UserAccount requireStaff(Long accountId) {
        return accounts.findById(accountId).filter(UserAccount::isEnabled)
                .filter(account -> STAFF_ROLES.contains(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    private static void requireOwnedByStaff(StoreOrder order, UserAccount staff) {
        if ("ROLE_SELLER".equals(staff.getRole()) && !staff.getId().equals(order.getSellerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Đơn hàng nằm ngoài phạm vi xử lý của bạn.");
        }
    }

    private static Payment payment(StoreOrder order) {
        return payment(order, null);
    }

    private static Payment payment(StoreOrder order, SepaySandboxClient.Checkout checkout) {
        return new Payment(order.paymentStatus(), order.getStatus(), order.getPaymentConfirmedBy(),
                order.getPaymentConfirmedAt(), checkout);
    }

    public record Payment(OrderPaymentStatus paymentStatus, OrderStatus orderStatus, Long paymentConfirmedBy,
                          LocalDateTime paymentConfirmedAt, SepaySandboxClient.Checkout checkout) {}
}
