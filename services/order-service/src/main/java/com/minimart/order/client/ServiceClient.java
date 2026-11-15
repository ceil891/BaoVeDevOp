package com.minimart.order.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class ServiceClient {
    private static final Logger log = LoggerFactory.getLogger(ServiceClient.class);
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${catalog.service.url}")
    private String catalogUrl;

    @Value("${customer.service.url}")
    private String customerUrl;

    @Value("${shipping.service.url}")
    private String shippingUrl;

    private HttpHeaders traceHeaders(String traceId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Trace-Id", traceId);
        return headers;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> reserveStock(Long productId, int quantity, String traceId) {
        String url = catalogUrl + "/api/catalog/products/" + productId + "/reserve?quantity=" + quantity;
        HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> releaseStock(Long productId, int quantity, String traceId) {
        String url = catalogUrl + "/api/catalog/products/" + productId + "/release?quantity=" + quantity;
        HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> deductBalance(Long customerId, BigDecimal amount, String traceId) {
        String url = customerUrl + "/api/customers/" + customerId + "/deduct?amount=" + amount;
        HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> refundBalance(Long customerId, BigDecimal amount, String traceId) {
        String url = customerUrl + "/api/customers/" + customerId + "/refund?amount=" + amount;
        HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, entity, Map.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getProduct(Long productId, String traceId) {
        String url = catalogUrl + "/api/catalog/products/" + productId;
        HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getCustomer(Long customerId, String traceId) {
        String url = customerUrl + "/api/customers/" + customerId;
        HttpEntity<Void> entity = new HttpEntity<>(traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);
        return resp.getBody();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> createShipment(Long orderId, String address, String traceId) {
        String url = shippingUrl + "/api/shipping";
        Map<String, Object> body = Map.of("orderId", orderId, "address", address);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, traceHeaders(traceId));
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
        return resp.getBody();
    }
}
