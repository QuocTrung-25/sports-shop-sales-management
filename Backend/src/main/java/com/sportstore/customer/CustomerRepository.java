package com.sportstore.customer;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import com.sportstore.order.OrderChannel;
import com.sportstore.order.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    List<Customer> findByFullNameContainingIgnoreCaseOrPhoneContaining(String name, String phone);
    boolean existsByPhone(String phone);
    Optional<Customer> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Customer c WHERE c.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") Long id);
    Optional<Customer> findByPhone(String phone);

    List<Customer> findAllByIdIn(Collection<Long> ids);

    @Query(value = """
            select c.id from Customer c
            where exists (select o.id from StoreOrder o where o.customerId = c.id
              and (o.sellerId = :sellerId
                   or (o.sellerId is null and o.channel = :online and o.status = :pending)))
              and (:search is null
                   or lower(c.fullName) like lower(concat('%', :search, '%'))
                   or c.phone like concat('%', :search, '%'))
            """,
            countQuery = """
                    select count(c.id) from Customer c
                    where exists (select o.id from StoreOrder o where o.customerId = c.id
                      and (o.sellerId = :sellerId
                           or (o.sellerId is null and o.channel = :online and o.status = :pending)))
                      and (:search is null
                           or lower(c.fullName) like lower(concat('%', :search, '%'))
                           or c.phone like concat('%', :search, '%'))
                    """)
    Page<Long> searchSellerCustomerIds(@Param("sellerId") Long sellerId,
                                       @Param("online") OrderChannel online,
                                       @Param("pending") OrderStatus pending,
                                       @Param("search") String search,
                                       Pageable pageable);
}
