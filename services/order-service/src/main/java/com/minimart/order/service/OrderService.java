package com.minimart.order.service;

import com.minimart.order.client.ServiceClient;
import com.minimart.order.dto.CartResponse;
import com.minimart.order.dto.OrderItemRequest;
import com.minimart.order.model.CartItem;
import com.minimart.order.model.Order;
import com.minimart.order.model.OrderItem;
import com.minimart.order.repository.CartItemRepository;
import com.minimart.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final ServiceClient serviceClient;

    public Order getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found: " + id));
    }

    /**
     * Tương thích ngược: Đặt hàng 1 sản phẩm
     */
    @Transactional
    public Order placeOrder(Long customerId, Long productId, int quantity, String traceId) {
        return placeOrder(customerId, List.of(new OrderItemRequest(productId, quantity)), traceId);
    }

    /**
     * Đặt hàng nhiều sản phẩm (Multi-Item Order) kèm Idempotency Key & Saga Orchestration 6 Bước
     */
    @Transactional
    public Order placeOrder(Long customerId, List<OrderItemRequest> itemRequests, String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put("trace.id", traceId);
        }
        try {
            if (itemRequests == null || itemRequests.isEmpty()) {
                throw new IllegalArgumentException("Order items list cannot be empty");
            }

            // --- BƯỚC 1: TÍNH TOÁN & TẠO ĐƠN HÀNG PENDING ---
            log.info("Step 1: Creating multi-item order for customer={} with {} items", customerId, itemRequests.size());

            Map<String, Object> customer = serviceClient.getCustomer(customerId, traceId);
            String address = (String) customer.getOrDefault("address", "");

            BigDecimal totalAmount = BigDecimal.ZERO;
            List<OrderItem> orderItems = new ArrayList<>();

            for (OrderItemRequest req : itemRequests) {
                Map<String, Object> product = serviceClient.getProduct(req.getProductId(), traceId);
                BigDecimal unitPrice = new BigDecimal(product.get("price").toString());
                String productName = (String) product.getOrDefault("name", "Product #" + req.getProductId());
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(req.getQuantity()));
                totalAmount = totalAmount.add(subtotal);

                OrderItem item = OrderItem.builder()
                        .productId(req.getProductId())
                        .productName(productName)
                        .unitPrice(unitPrice)
                        .quantity(req.getQuantity())
                        .subtotal(subtotal)
                        .build();
                orderItems.add(item);
            }

            Order order = Order.builder()
                    .customerId(customerId)
                    .productId(orderItems.get(0).getProductId()) // Cho tương thích backward
                    .quantity(orderItems.get(0).getQuantity())   // Cho tương thích backward
                    .totalAmount(totalAmount)
                    .status("PENDING")
                    .items(orderItems)
                    .build();

            // Gán orderId cho từng OrderItem
            for (OrderItem item : orderItems) {
                item.setOrderId(order.getId());
            }

            order = orderRepository.save(order);
            log.info("Step 1: Order {} created with status PENDING, total={}", order.getId(), totalAmount);

            // --- BƯỚC 2: GIỮ TỒN KHO TỪNG SẢN PHẨM (IDEMPOTENT) ---
            List<OrderItem> reservedItems = new ArrayList<>();
            for (OrderItem item : orderItems) {
                String reserveIdempotencyKey = "ORDER-" + order.getId() + "-RESERVE-PROD-" + item.getProductId();
                log.info("Step 2: Reserving stock product={} qty={} key={}", item.getProductId(), item.getQuantity(), reserveIdempotencyKey);

                Map<String, Object> stockResult = serviceClient.reserveStock(
                        item.getProductId(), item.getQuantity(), reserveIdempotencyKey, traceId);

                if (!Boolean.TRUE.equals(stockResult.get("success"))) {
                    // Nhả tồn kho cho các món đã giữ trước đó
                    for (OrderItem resItem : reservedItems) {
                        String releaseKey = "ORDER-" + order.getId() + "-RELEASE-PROD-" + resItem.getProductId();
                        serviceClient.releaseStock(resItem.getProductId(), resItem.getQuantity(), releaseKey, traceId);
                    }
                    order.setStatus("CANCELLED");
                    order.setCancelReason("Insufficient stock for: " + item.getProductName());
                    order.setUpdatedAt(LocalDateTime.now());
                    orderRepository.save(order);
                    log.warn("Step 2: Stock reserve failed for order {} on product {}", order.getId(), item.getProductId());
                    return order;
                }
                reservedItems.add(item);
            }
            log.info("Step 2: All {} items stock reserved for order {}", reservedItems.size(), order.getId());

            // --- BƯỚC 3: TRỪ TIỀN VÍ KHÁCH HÀNG (IDEMPOTENT) ---
            String deductIdempotencyKey = "ORDER-" + order.getId() + "-DEDUCT";
            log.info("Step 3: Deducting balance amount={} from customer={} key={}", totalAmount, customerId, deductIdempotencyKey);

            Map<String, Object> balanceResult = serviceClient.deductBalance(
                    customerId, totalAmount, deductIdempotencyKey, traceId);

            if (!Boolean.TRUE.equals(balanceResult.get("success"))) {
                // Nhả toàn bộ tồn kho đã giữ
                for (OrderItem resItem : reservedItems) {
                    String releaseKey = "ORDER-" + order.getId() + "-RELEASE-PROD-" + resItem.getProductId();
                    serviceClient.releaseStock(resItem.getProductId(), resItem.getQuantity(), releaseKey, traceId);
                }
                order.setStatus("CANCELLED");
                order.setCancelReason("Insufficient balance");
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                log.warn("Step 3: Balance deduction failed for order {}", order.getId());
                return order;
            }
            log.info("Step 3: Balance deducted for order {}", order.getId());

            // --- BƯỚC 4: LẬP PHIẾU GIAO HÀNG ---
            log.info("Step 4: Creating shipment for order={} address={}", order.getId(), address);
            Map<String, Object> shippingResult;
            try {
                shippingResult = serviceClient.createShipment(order.getId(), address, traceId);
            } catch (Exception e) {
                log.warn("Step 4: Shipping service call failed for order {} - {}", order.getId(), e.getMessage());
                // Bù trừ Bước 5
                compensate(order, customerId, totalAmount, reservedItems, traceId);
                order.setStatus("CANCELLED");
                order.setCancelReason("Shipping service unavailable: " + e.getMessage());
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                return order;
            }

            boolean shippingAccepted = Boolean.TRUE.equals(shippingResult.get("accepted"));

            if (!shippingAccepted) {
                // --- BƯỚC 5: TỪ CHỐI -> HOÀN TIỀN & NHẢ KHO ---
                String reason = (String) shippingResult.getOrDefault("reason", "Shipping rejected");
                log.warn("Step 4-5: Shipping rejected for order {} reason='{}' - triggering compensation", order.getId(), reason);

                compensate(order, customerId, totalAmount, reservedItems, traceId);

                // --- BƯỚC 6: KẾT ĐƠN CANCELLED ---
                order.setStatus("CANCELLED");
                order.setCancelReason(reason);
                order.setUpdatedAt(LocalDateTime.now());
                orderRepository.save(order);
                log.info("Step 6: Order {} CANCELLED - balance refunded, stock released", order.getId());
                return order;
            }

            // --- BƯỚC 6: KẾT ĐƠN CONFIRMED ---
            order.setStatus("CONFIRMED");
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);
            log.info("Step 6: Order {} CONFIRMED successfully", order.getId());
            return order;

        } finally {
            MDC.remove("trace.id");
        }
    }

    /**
     * Bù trừ giao dịch Saga (Hoàn tiền + Nhả toàn bộ tồn kho với Idempotency Key)
     */
    private void compensate(Order order, Long customerId, BigDecimal totalAmount, List<OrderItem> reservedItems, String traceId) {
        String refundIdempotencyKey = "ORDER-" + order.getId() + "-REFUND";
        serviceClient.refundBalance(customerId, totalAmount, refundIdempotencyKey, traceId);

        for (OrderItem item : reservedItems) {
            String releaseKey = "ORDER-" + order.getId() + "-RELEASE-PROD-" + item.getProductId();
            serviceClient.releaseStock(item.getProductId(), item.getQuantity(), releaseKey, traceId);
        }
    }

    // ── GIỎ HÀNG (CART OPERATIONS) ───────────────────────────────────────────

    public CartResponse getCart(Long customerId) {
        List<CartItem> items = cartItemRepository.findByCustomerId(customerId);
        List<CartResponse.CartItemDto> itemDtos = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int totalQty = 0;

        for (CartItem ci : items) {
            Map<String, Object> product = serviceClient.getProduct(ci.getProductId(), null);
            BigDecimal unitPrice = new BigDecimal(product.get("price").toString());
            String name = (String) product.getOrDefault("name", "Product #" + ci.getProductId());
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(ci.getQuantity()));

            total = total.add(subtotal);
            totalQty += ci.getQuantity();

            itemDtos.add(CartResponse.CartItemDto.builder()
                    .productId(ci.getProductId())
                    .productName(name)
                    .unitPrice(unitPrice)
                    .quantity(ci.getQuantity())
                    .subtotal(subtotal)
                    .build());
        }

        return CartResponse.builder()
                .customerId(customerId)
                .items(itemDtos)
                .totalAmount(total)
                .totalQuantity(totalQty)
                .build();
    }

    @Transactional
    public CartResponse addToCart(Long customerId, Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }

        CartItem item = cartItemRepository.findByCustomerIdAndProductId(customerId, productId)
                .orElse(CartItem.builder()
                        .customerId(customerId)
                        .productId(productId)
                        .quantity(0)
                        .build());

        item.setQuantity(item.getQuantity() + quantity);
        item.setUpdatedAt(LocalDateTime.now());
        cartItemRepository.save(item);

        return getCart(customerId);
    }

    @Transactional
    public CartResponse removeFromCart(Long customerId, Long productId) {
        cartItemRepository.deleteByCustomerIdAndProductId(customerId, productId);
        return getCart(customerId);
    }

    @Transactional
    public void clearCart(Long customerId) {
        cartItemRepository.deleteByCustomerId(customerId);
    }

    @Transactional
    public Order checkoutCart(Long customerId, String traceId) {
        List<CartItem> cartItems = cartItemRepository.findByCustomerId(customerId);
        if (cartItems.isEmpty()) {
            throw new IllegalArgumentException("Cart is empty for customer " + customerId);
        }

        List<OrderItemRequest> requests = cartItems.stream()
                .map(ci -> new OrderItemRequest(ci.getProductId(), ci.getQuantity()))
                .toList();

        Order order = placeOrder(customerId, requests, traceId);

        // Nếu đơn đặt thành công (CONFIRMED), tự động dọn sạch giỏ hàng
        if ("CONFIRMED".equalsIgnoreCase(order.getStatus())) {
            clearCart(customerId);
        }

        return order;
    }
}
