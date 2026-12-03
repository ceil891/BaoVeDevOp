package com.minimart.order.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

@Component
public class ServiceClient {
    private static final Logger log = LoggerFactory.getLogger(ServiceClient.class);
    private final RestTemplate restTemplate;

    @Value("${catalog.service.url}")
    private String catalogUrl;

    @Value("${customer.service.url}")
    private String customerUrl;

    @Value("${shipping.service.url}")
    private String shippingUrl;

    public ServiceClient(RestTemplateBuilder builder) {
        // Cấu hình Timeout: 3s connect timeout, 5s read timeout
        this.restTemplate = builder
                .setConnectTimeout(Duration.ofMillis(3000))
                .setReadTimeout(Duration.ofMillis(5000))
                .build();
    }

    private HttpHeaders createHeaders(String traceId, String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (traceId != null && !traceId.isBlank()) {
            headers.set("X-Trace-Id", traceId);
        }
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            headers.set("X-Idempotency-Key", idempotencyKey);
        }
        return headers;
    }

    // ── CATALOG SERVICE CALLS (Resilience4j CircuitBreaker + Retry) ───────────

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "catalogService", fallbackMethod = "reserveStockFallback")
    @Retry(name = "catalogService")
    public Map<String, Object> reserveStock(Long productId, int quantity, String idempotencyKey, String traceId) {
        String url = catalogUrl + "/api/catalog/products/" + productId + "/reserve?quantity=" + quantity;
        HttpEntity<Void> entity = new HttpEntity<>(createHeaders(traceId, idempotencyKey));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    public Map<String, Object> reserveStockFallback(Long productId, int quantity, String idempotencyKey, String traceId, Throwable t) {
        log.error("Resilience4j Fallback: reserveStock failed for product {} - {}", productId, t.getMessage());
        return Map.of("success", false, "message", "Catalog service unavailable (Circuit Breaker): " + t.getMessage());
    }

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "catalogService", fallbackMethod = "releaseStockFallback")
    @Retry(name = "catalogService")
    public Map<String, Object> releaseStock(Long productId, int quantity, String idempotencyKey, String traceId) {
        String url = catalogUrl + "/api/catalog/products/" + productId + "/release?quantity=" + quantity;
        HttpEntity<Void> entity = new HttpEntity<>(createHeaders(traceId, idempotencyKey));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    public Map<String, Object> releaseStockFallback(Long productId, int quantity, String idempotencyKey, String traceId, Throwable t) {
        log.error("Resilience4j Fallback: releaseStock failed for product {} - {}", productId, t.getMessage());
        return Map.of("success", false, "message", "Catalog service unavailable (Circuit Breaker): " + t.getMessage());
    }

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "catalogService")
    @Retry(name = "catalogService")
    public Map<String, Object> getProduct(Long productId, String traceId) {
        String url = catalogUrl + "/api/catalog/products/" + productId;
        HttpEntity<Void> entity = new HttpEntity<>(createHeaders(traceId, null));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
        return resp.getBody();
    }

    // ── CUSTOMER SERVICE CALLS (Resilience4j CircuitBreaker + Retry) ──────────

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "customerService", fallbackMethod = "deductBalanceFallback")
    @Retry(name = "customerService")
    public Map<String, Object> deductBalance(Long customerId, BigDecimal amount, String idempotencyKey, String traceId) {
        String url = customerUrl + "/api/customers/" + customerId + "/deduct?amount=" + amount;
        HttpEntity<Void> entity = new HttpEntity<>(createHeaders(traceId, idempotencyKey));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    public Map<String, Object> deductBalanceFallback(Long customerId, BigDecimal amount, String idempotencyKey, String traceId, Throwable t) {
        log.error("Resilience4j Fallback: deductBalance failed for customer {} - {}", customerId, t.getMessage());
        return Map.of("success", false, "message", "Customer service unavailable (Circuit Breaker): " + t.getMessage());
    }

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "customerService", fallbackMethod = "refundBalanceFallback")
    @Retry(name = "customerService")
    public Map<String, Object> refundBalance(Long customerId, BigDecimal amount, String idempotencyKey, String traceId) {
        String url = customerUrl + "/api/customers/" + customerId + "/refund?amount=" + amount;
        HttpEntity<Void> entity = new HttpEntity<>(createHeaders(traceId, idempotencyKey));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    public Map<String, Object> refundBalanceFallback(Long customerId, BigDecimal amount, String idempotencyKey, String traceId, Throwable t) {
        log.error("Resilience4j Fallback: refundBalance failed for customer {} - {}", customerId, t.getMessage());
        return Map.of("success", false, "message", "Customer service unavailable (Circuit Breaker): " + t.getMessage());
    }

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "customerService")
    @Retry(name = "customerService")
    public Map<String, Object> getCustomer(Long customerId, String traceId) {
        String url = customerUrl + "/api/customers/" + customerId;
        HttpEntity<Void> entity = new HttpEntity<>(createHeaders(traceId, null));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
        return resp.getBody();
    }

    // ── SHIPPING SERVICE CALLS (Resilience4j CircuitBreaker + Retry) ──────────

    @SuppressWarnings("unchecked")
    @CircuitBreaker(name = "shippingService")
    @Retry(name = "shippingService")
    public Map<String, Object> createShipment(Long orderId, String address, String traceId) {
        String url = shippingUrl + "/api/shipping";
        Map<String, Object> body = Map.of("orderId", orderId, "address", address);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, createHeaders(traceId, null));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
        return resp.getBody();
    }
}
