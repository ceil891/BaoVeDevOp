package com.minimart.order.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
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

    private HttpHeaders traceHeaders(String traceId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Trace-Id", traceId);
        return headers;
    }

    /**
     * Gọi API kèm cơ chế Retry 3 lần đối với lỗi kết nối mạng tạm thời (Timeout/Connection Refused)
     */
    private <T> T executeWithRetry(String operationName, java.util.function.Supplier<T> call) {
        int maxAttempts = 3;
        int delayMs = 500;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return call.get();
            } catch (ResourceAccessException ex) {
                log.warn("Attempt {}/{} failed for {}: {}", attempt, maxAttempts, operationName, ex.getMessage());
                if (attempt == maxAttempts) {
                    throw ex;
                }
                try {
                    Thread.sleep(delayMs * attempt);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        throw new RuntimeException("Failed after " + maxAttempts + " attempts: " + operationName);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> reserveStock(Long productId, int quantity, String traceId) {
        return executeWithRetry("reserveStock", () -> {
            String url = catalogUrl + "/api/catalog/products/" + productId + "/reserve?quantity=" + quantity;
            HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
            return resp.getBody();
        });
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> releaseStock(Long productId, int quantity, String traceId) {
        return executeWithRetry("releaseStock", () -> {
            String url = catalogUrl + "/api/catalog/products/" + productId + "/release?quantity=" + quantity;
            HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
            return resp.getBody();
        });
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> deductBalance(Long customerId, BigDecimal amount, String traceId) {
        return executeWithRetry("deductBalance", () -> {
            String url = customerUrl + "/api/customers/" + customerId + "/deduct?amount=" + amount;
            HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
            return resp.getBody();
        });
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> refundBalance(Long customerId, BigDecimal amount, String traceId) {
        return executeWithRetry("refundBalance", () -> {
            String url = customerUrl + "/api/customers/" + customerId + "/refund?amount=" + amount;
            HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
            return resp.getBody();
        });
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getProduct(Long productId, String traceId) {
        return executeWithRetry("getProduct", () -> {
            String url = catalogUrl + "/api/catalog/products/" + productId;
            HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            return resp.getBody();
        });
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getCustomer(Long customerId, String traceId) {
        return executeWithRetry("getCustomer", () -> {
            String url = customerUrl + "/api/customers/" + customerId;
            HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
            return resp.getBody();
        });
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> createShipment(Long orderId, String address, String traceId) {
        return executeWithRetry("createShipment", () -> {
            String url = shippingUrl + "/api/shipping";
            Map<String, Object> body = Map.of("orderId", orderId, "address", address);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, traceHeaders(traceId));
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
            return resp.getBody();
        });
    }
}
