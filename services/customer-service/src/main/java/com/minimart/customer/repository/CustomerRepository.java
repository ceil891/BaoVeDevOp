package com.minimart.customer.repository;

import com.minimart.customer.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    @Modifying
    @Query("UPDATE Customer c SET c.walletBalance = c.walletBalance - :amount WHERE c.id = :id AND c.walletBalance >= :amount")
    int deductBalance(Long id, java.math.BigDecimal amount);

    @Modifying
    @Query("UPDATE Customer c SET c.walletBalance = c.walletBalance + :amount WHERE c.id = :id")
    int refundBalance(Long id, java.math.BigDecimal amount);
}
