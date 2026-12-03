package com.minimart.customer.repository;

import com.minimart.customer.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByEmail(String email);

    boolean existsByEmail(String email);

    @Modifying
    @Query("UPDATE Customer c SET c.walletBalance = c.walletBalance - :amount WHERE c.id = :id AND c.walletBalance >= :amount")
    int deductBalance(Long id, BigDecimal amount);

    @Modifying
    @Query("UPDATE Customer c SET c.walletBalance = c.walletBalance + :amount WHERE c.id = :id")
    int refundBalance(Long id, BigDecimal amount);
}
