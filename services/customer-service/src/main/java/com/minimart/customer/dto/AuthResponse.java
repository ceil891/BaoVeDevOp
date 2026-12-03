package com.minimart.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {
    private String token;
    private Long customerId;
    private String name;
    private String email;
    private String role;
    private String address;
    private BigDecimal walletBalance;
}
