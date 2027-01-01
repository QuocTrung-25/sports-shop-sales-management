package com.sportstore.customer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.sportstore.config.ApiException;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customers;
    private final UserAccountRepository accounts;

    public CustomerService(CustomerRepository customers, UserAccountRepository accounts) {
        this.customers = customers;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<CustomerSummary> search(String query) {
        List<Customer> result;
        if (query == null || query.isBlank()) {
            result = customers.findAll();
        } else {
            String value = query.trim();
            result = customers.findByFullNameContainingIgnoreCaseOrPhoneContaining(value, value);
        }
        return result.stream().map(CustomerSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CustomerSummary> searchForSeller(String query, String username) {
        Long sellerId = requireSellerId(username);
        String value = query == null ? "" : query.trim();
        Map<Long, BigDecimal> spendByCustomer = customers.sumCompletedPaidSpendBySeller(sellerId).stream()
                .collect(Collectors.toMap(
                        CustomerRepository.SellerCustomerSpend::getCustomerId,
                        CustomerRepository.SellerCustomerSpend::getTotalSpent,
                        BigDecimal::add));
        return customers.findCustomersForSeller(sellerId, value).stream()
                .map(customer -> CustomerSummary.from(
                        customer, spendByCustomer.getOrDefault(customer.getId(), BigDecimal.ZERO)))
                .toList();
    }

    public Long requireSellerId(String username) {
        UserAccount seller = accounts.findByUsername(username)
                .filter(UserAccount::isEnabled)
                .filter(account -> "ROLE_SELLER".equals(account.getRole()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Tài khoản seller không hợp lệ."));
        return seller.getId();
    }

    @Transactional
    public Customer createAtCounter(CreateCustomerRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Họ tên khách hàng là bắt buộc.");
        }
        if (request.phone() == null || request.phone().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số điện thoại khách hàng là bắt buộc.");
        }

        String name = request.name().trim();
        String phone = normalizePhone(request.phone());
        if (name.length() > 150) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Họ tên không được dài quá 150 ký tự.");
        }
        if (!phone.matches("\\+?[0-9]{8,19}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số điện thoại phải có từ 8 đến 20 chữ số.");
        }
        if (customers.existsByPhone(phone)) {
            throw new ApiException(HttpStatus.CONFLICT, "Số điện thoại này đã được đăng ký cho khách hàng khác.");
        }

        Customer customer = new Customer();
        customer.setFullName(name);
        customer.setPhone(phone);
        customer.setAddress(request.address() != null && !request.address().isBlank()
                ? request.address().trim() : null);
        customer.setTier("STANDARD");
        customer.setTotalSpent(BigDecimal.ZERO);
        customer.setUserId(null);
        try {
            return customers.saveAndFlush(customer);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Số điện thoại này đã được đăng ký cho khách hàng khác.");
        }
    }

    private String normalizePhone(String phone) {
        return phone.trim().replaceAll("[\\s()\\-]", "");
    }

    public record CreateCustomerRequest(String name, String phone, String address) {
    }
}
