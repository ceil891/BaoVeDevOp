package com.minimart.customer.controller;

import com.minimart.customer.dto.AuthResponse;
import com.minimart.customer.dto.LoginRequest;
import com.minimart.customer.dto.RegisterRequest;
import com.minimart.customer.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @RequestBody RegisterRequest request,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        try {
            AuthResponse response = authService.register(request, traceId);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "BAD_REQUEST", "message", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest request,
            @RequestHeader(value = "X-Trace-Id", required = false, defaultValue = "") String traceId) {
        try {
            AuthResponse response = authService.login(request, traceId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", e.getMessage()));
        }
    }
}
