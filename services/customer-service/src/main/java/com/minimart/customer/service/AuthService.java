package com.minimart.customer.service;

import com.minimart.customer.dto.AuthResponse;
import com.minimart.customer.dto.LoginRequest;
import com.minimart.customer.dto.RegisterRequest;
import com.minimart.customer.model.Customer;
import com.minimart.customer.repository.CustomerRepository;
import com.minimart.customer.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request, String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put("trace.id", traceId);
        }
        try {
            log.info("Registering new customer with email: {}", request.getEmail());

            if (customerRepository.existsByEmail(request.getEmail())) {
                throw new IllegalArgumentException("Email already registered: " + request.getEmail());
            }

            Customer customer = Customer.builder()
                    .name(request.getName())
                    .email(request.getEmail())
                    .password(passwordEncoder.encode(request.getPassword()))
                    .role("ROLE_CUSTOMER")
                    .address(request.getAddress())
                    .walletBalance(new BigDecimal("1000000.00")) // Tặng 1.000.000 VND khi đăng ký mới
                    .build();

            customer = customerRepository.save(customer);
            log.info("Customer registered successfully with id: {}", customer.getId());

            String token = jwtService.generateToken(customer);

            return AuthResponse.builder()
                    .token(token)
                    .customerId(customer.getId())
                    .name(customer.getName())
                    .email(customer.getEmail())
                    .role(customer.getRole())
                    .address(customer.getAddress())
                    .walletBalance(customer.getWalletBalance())
                    .build();
        } finally {
            MDC.remove("trace.id");
        }
    }

    public AuthResponse login(LoginRequest request, String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put("trace.id", traceId);
        }
        try {
            log.info("Customer login attempt: {}", request.getEmail());

            Customer customer = customerRepository.findByEmail(request.getEmail())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

            if (!passwordEncoder.matches(request.getPassword(), customer.getPassword())) {
                log.warn("Login failed: password mismatch for email {}", request.getEmail());
                throw new IllegalArgumentException("Invalid email or password");
            }

            log.info("Customer {} logged in successfully", customer.getId());
            String token = jwtService.generateToken(customer);

            return AuthResponse.builder()
                    .token(token)
                    .customerId(customer.getId())
                    .name(customer.getName())
                    .email(customer.getEmail())
                    .role(customer.getRole())
                    .address(customer.getAddress())
                    .walletBalance(customer.getWalletBalance())
                    .build();
        } finally {
            MDC.remove("trace.id");
        }
    }
}
