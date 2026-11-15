package com.minimart.order.service;

import com.minimart.order.client.ServiceClient;
import com.minimart.order.model.Order;
import com.minimart.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private final OrderRepository orderRepository;
    private final ServiceClient serviceClient;

    public Order getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found: " + id));
    }

    /**
     * Luồng 6 bước:
     * 1. Tạo đơn PENDING
     * 2. Giữ tồn kho (catalog)
     * 3. Trừ tiền (customer)
     * 4. Lập phiếu giao (shipping) — có thể từ chối
     * 5. Nếu từ chối: hoàn tiền + hoàn tồn kho
     * 6. Kết đơn CONFIRMED hoặc CANCELLED
     */
    @Transactional
    public Order placeOrder(Long customerId, Long productId, int quantity, String traceId) {
        MDC.put("trace.id", traceId);
        try {
            // --- Bước 1: Tạo đơn PENDING ---
            log.info("Step 1: Creating order for customer={} product={} qty={}", customerId, productId, quantity);

            // Lấy thông tin sản phẩm để tính giá
            Map<String, Object> product = serviceClient.getProduct(productId, traceId);
            BigDecimal price = new BigDecimal(product.get("price").toString());
            BigDecimal totalAmount = price.multiply(BigDecimal.valueOf(quantity));

            // Lấy địa chỉ khách hàng
            Map<String, Object> customer = serviceClient.getCustomer(customerId, traceId);
            String address = (String) customer.getOrDefault("address", "");

            Order order = new Order();
            order.setCustomerId(customerId);
            order.setProductId(productId);
            order.setQuantity(quantity);
            order.setTotalAmount(totalAmount);
            order.setStatus("PENDING");
            order = orderRepository.save(order);
            log.info("Step 1: Order {} created with status PENDING", order.getId());

            // --- Bước 2: Giữ tồn kho ---
            log.info("Step 2: Reserving stock for product={} qty={}", productId, quantity);
            Map<String, Object> stockResult = serviceClient.reserveStock(productId, quantity, traceId);
            if (!Boolean.TRUE.equals(stockResult.get("success"))) {
                order.setStatus("CANCELLED");
                order.setCancelReason("Insufficient stock");
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                log.warn("Step 2: Stock reserve failed for order {}", order.getId());
                return order;
            }
            log.info("Step 2: Stock reserved for order {}", order.getId());

            // --- Bước 3: Trừ tiền ---
            log.info("Step 3: Deducting balance amount={} from customer={}", totalAmount, customerId);
            Map<String, Object> balanceResult = serviceClient.deductBalance(customerId, totalAmount, traceId);
            if (!Boolean.TRUE.equals(balanceResult.get("success"))) {
                // Hoàn tồn kho
                serviceClient.releaseStock(productId, quantity, traceId);
                order.setStatus("CANCELLED");
                order.setCancelReason("Insufficient balance");
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                log.warn("Step 3: Balance deduction failed for order {}", order.getId());
                return order;
            }
            log.info("Step 3: Balance deducted for order {}", order.getId());

            // --- Bước 4: Lập phiếu giao ---
            log.info("Step 4: Creating shipment for order={} address={}", order.getId(), address);
            Map<String, Object> shippingResult;
            try {
                shippingResult = serviceClient.createShipment(order.getId(), address, traceId);
            } catch (Exception e) {
                // order-service log WARN kèm ngoại lệ — đây là hậu quả
                log.warn("Step 4: Shipping service call failed for order {} - inter-service call exception",
                        order.getId(), e);
                // Hoàn tiền + tồn kho
                serviceClient.refundBalance(customerId, totalAmount, traceId);
                serviceClient.releaseStock(productId, quantity, traceId);
                order.setStatus("CANCELLED");
                order.setCancelReason("Shipping service unavailable: " + e.getMessage());
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                return order;
            }

            boolean shippingAccepted = Boolean.TRUE.equals(shippingResult.get("accepted"));

            if (!shippingAccepted) {
                // --- Bước 5: Từ chối — hoàn tiền + tồn kho ---
                String reason = (String) shippingResult.getOrDefault("reason", "Shipping rejected");
                log.warn("Step 4-5: Shipping rejected for order {} reason='{}' - triggering refund and stock release",
                        order.getId(), reason);

                serviceClient.refundBalance(customerId, totalAmount, traceId);
                serviceClient.releaseStock(productId, quantity, traceId);

                // --- Bước 6: Kết đơn CANCELLED ---
                order.setStatus("CANCELLED");
                order.setCancelReason(reason);
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                log.info("Step 6: Order {} CANCELLED - balance refunded, stock released", order.getId());
                return order;
            }

            // --- Bước 6: Kết đơn CONFIRMED ---
            order.setStatus("CONFIRMED");
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);
            log.info("Step 6: Order {} CONFIRMED", order.getId());
            return order;

        } finally {
            MDC.remove("trace.id");
        }
    }
}
