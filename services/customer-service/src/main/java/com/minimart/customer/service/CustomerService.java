package com.minimart.customer.service;

import com.minimart.customer.model.Customer;
import com.minimart.customer.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomerService {
    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);
    private final CustomerRepository customerRepository;

    public List<Customer> getAll() {
        return customerRepository.findAll();
    }

    public Customer getCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Customer not found: " + id));
    }

    public Customer createCustomer(Customer customer) {
        return customerRepository.save(customer);
    }

    @Transactional
    public Map<String, Object> deductBalance(Long customerId, BigDecimal amount, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            int updated = customerRepository.deductBalance(customerId, amount);
            if (updated == 0) {
                log.warn("Insufficient balance for customer {} amount={}", customerId, amount);
                return Map.of("success", false, "message", "Insufficient wallet balance");
            }
            log.info("Deducted {} from customer {}", amount, customerId);
            return Map.of("success", true, "message", "Balance deducted");
        } finally {
            MDC.remove("trace.id");
        }
    }

    @Transactional
    public Map<String, Object> refundBalance(Long customerId, BigDecimal amount, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            customerRepository.refundBalance(customerId, amount);
            log.info("Refunded {} to customer {}", amount, customerId);
            return Map.of("success", true, "message", "Balance refunded");
        } finally {
            MDC.remove("trace.id");
        }
    }
}
