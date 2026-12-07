package com.minimart.customer.service;

import com.minimart.customer.model.Customer;
import com.minimart.customer.model.IdempotentRecord;
import com.minimart.customer.repository.CustomerRepository;
import com.minimart.customer.repository.IdempotentRecordRepository;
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
    private final IdempotentRecordRepository idempotentRecordRepository;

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
    public Map<String, Object> deductBalance(Long customerId, BigDecimal amount, String idempotencyKey, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                if (idempotentRecordRepository.existsByIdempotencyKey(idempotencyKey)) {
                    log.info("Idempotent request detected for key {}. Returning cached success without re-deducting.", idempotencyKey);
                    return Map.of("success", true, "message", "Balance deducted (idempotent duplicate)");
                }
            }

            int updated = customerRepository.deductBalance(customerId, amount);
            if (updated == 0) {
                log.warn("Insufficient balance for customer {} amount={}", customerId, amount);
                return Map.of("success", false, "message", "Insufficient wallet balance");
            }

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotentRecordRepository.save(IdempotentRecord.builder()
                        .idempotencyKey(idempotencyKey)
                        .customerId(customerId)
                        .operation("DEDUCT")
                        .amount(amount)
                        .build());
            }

            log.info("Deducted {} from customer {}", amount, customerId);
            return Map.of("success", true, "message", "Balance deducted");
        } finally {
            MDC.remove("trace.id");
        }
    }

    @Transactional
    public Map<String, Object> refundBalance(Long customerId, BigDecimal amount, String idempotencyKey, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                if (idempotentRecordRepository.existsByIdempotencyKey(idempotencyKey)) {
                    log.info("Idempotent refund request detected for key {}. Returning cached success without re-refunding.", idempotencyKey);
                    return Map.of("success", true, "message", "Balance refunded (idempotent duplicate)");
                }
            }

            customerRepository.refundBalance(customerId, amount);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotentRecordRepository.save(IdempotentRecord.builder()
                        .idempotencyKey(idempotencyKey)
                        .customerId(customerId)
                        .operation("REFUND")
                        .amount(amount)
                        .build());
            }

            log.info("Refunded {} to customer {}", amount, customerId);
            return Map.of("success", true, "message", "Balance refunded");
        } finally {
            MDC.remove("trace.id");
        }
    }

    @Transactional
    public Customer topUpBalance(Long customerId, BigDecimal amount, String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put("trace.id", traceId);
        }
        try {
            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Top-up amount must be greater than 0");
            }
            Customer customer = getCustomer(customerId);
            customerRepository.refundBalance(customerId, amount);
            Customer updated = getCustomer(customerId);
            log.info("Top-up {} to customer {} - new balance={}", amount, customerId, updated.getWalletBalance());
            return updated;
        } finally {
            MDC.remove("trace.id");
        }
    }
}
