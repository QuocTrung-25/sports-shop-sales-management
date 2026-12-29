package com.sportstore.customer;

import java.math.BigDecimal;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

import com.sportstore.config.ApiException;
import com.sportstore.common.PageResponse;
import com.sportstore.order.OrderChannel;
import com.sportstore.order.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public List<Customer> search(String query) {
        if (query == null || query.isBlank()) return customers.findAll();
        String value = query.trim();
        return customers.findByFullNameContainingIgnoreCaseOrPhoneContaining(value, value);
    }

    @Transactional(readOnly = true)
    public PageResponse<Customer> searchSellerCustomers(Long sellerId, String query, Pageable pageable) {
        String search = query == null || query.isBlank() ? null : query.trim();
        Page<Long> ids = customers.searchSellerCustomerIds(sellerId, OrderChannel.ONLINE,
                OrderStatus.PENDING, search, pageable);
        if (ids.isEmpty()) {
            return new PageResponse<>(List.of(), ids.getNumber(), ids.getSize(),
                    ids.getTotalElements(), ids.getTotalPages());
        }

        Map<Long, Customer> byId = new HashMap<>();
        customers.findAllByIdIn(ids.getContent()).forEach(customer -> byId.put(customer.getId(), customer));
        Page<Customer> page = new PageImpl<>(ids.getContent().stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .toList(), pageable, ids.getTotalElements());
        return PageResponse.from(page);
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
