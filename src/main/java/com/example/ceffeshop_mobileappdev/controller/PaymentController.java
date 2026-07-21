package com.example.ceffeshop_mobileappdev.controller;

import com.example.ceffeshop_mobileappdev.entity.Order;
import com.example.ceffeshop_mobileappdev.entity.PaymentLog;
import com.example.ceffeshop_mobileappdev.repository.OrderRepository;
import com.example.ceffeshop_mobileappdev.repository.PaymentLogRepository;
import com.example.ceffeshop_mobileappdev.service.OrderStatusConstants;
import com.example.ceffeshop_mobileappdev.service.dto.ApiResponse;
import com.example.ceffeshop_mobileappdev.service.dto.OrderStatusUpdateDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentController.class);

    @Value("${payos.client-id}")
    private String payosClientId;

    @Value("${payos.api-key}")
    private String payosApiKey;

    @Value("${payos.checksum-key}")
    private String payosChecksumKey;

    private final OrderRepository orderRepository;
    private final PaymentLogRepository paymentLogRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostMapping("/create-link")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createPaymentLink(@RequestBody Map<String, Object> body) {
        try {
            // Nếu request có orderId (đơn hàng nội bộ đã tạo trước ở /api/mobile/orders/place),
            // dùng chính OrderID làm PayOS orderCode để webhook /webhook sau này đối chiếu ngược
            // lại đúng đơn hàng. Không có thì fallback theo timestamp như cũ (không đối soát được).
            long orderCode = body.get("orderId") != null
                    ? ((Number) body.get("orderId")).longValue()
                    : System.currentTimeMillis() % 1000000000L;
            int amount = 35000;
            if (body.get("amount") != null) {
                amount = ((Number) body.get("amount")).intValue();
            }

            String description = "CaffeShop Order";
            String returnUrl = "caffeshop://payment/success";
            String cancelUrl = "caffeshop://payment/cancel";

            // Build signature data string in alphabetical key order
            String signData = String.format("amount=%d&cancelUrl=%s&description=%s&orderCode=%d&returnUrl=%s",
                    amount, cancelUrl, description, orderCode, returnUrl);

            String signature = hmacSha256(signData, payosChecksumKey);

            Map<String, Object> reqBody = new HashMap<>();
            reqBody.put("orderCode", orderCode);
            reqBody.put("amount", amount);
            reqBody.put("description", description);
            reqBody.put("returnUrl", returnUrl);
            reqBody.put("cancelUrl", cancelUrl);
            reqBody.put("signature", signature);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-client-id", payosClientId);
            headers.set("x-api-key", payosApiKey);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(reqBody, headers);

            try {
                ResponseEntity<Map> response = restTemplate.postForEntity(
                        "https://api-merchant.payos.vn/v2/payment-requests", entity, Map.class);

                if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                    Map responseBody = response.getBody();
                    if ("00".equals(responseBody.get("code")) && responseBody.get("data") != null) {
                        Map data = (Map) responseBody.get("data");
                        Map<String, Object> res = new HashMap<>();
                        res.put("checkoutUrl", data.get("checkoutUrl"));
                        res.put("payosOrderCode", orderCode);
                        return ResponseEntity.ok(ApiResponse.success(res, "Tạo link thanh toán PayOS thành công"));
                    }
                }
            } catch (Exception payosErr) {
                LOG.warn("PayOS API direct call failed: {}", payosErr.getMessage());
            }

            // Fallback payment checkout link for development/testing
            Map<String, Object> fallbackData = new HashMap<>();
            fallbackData.put("checkoutUrl", "https://pay.payos.vn/web/" + UUID.randomUUID());
            fallbackData.put("payosOrderCode", orderCode);
            return ResponseEntity.ok(ApiResponse.success(fallbackData, "Tạo link thanh toán PayOS thành công (Dev Fallback)"));

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Lỗi tạo thanh toán PayOS: " + e.getMessage()));
        }
    }

    /**
     * Webhook/IPN từ PayOS khi giao dịch thanh toán hoàn tất (Non-Screen Function #4 "Payment
     * Gateway IPN Handler"). Verify chữ ký HMAC-SHA256 trước khi tin payload (BR-15/Payment BR-03).
     * PayOS ký trên chuỗi "key=value" của object "data", sắp xếp key theo alphabet.
     */
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, Object>> payosWebhook(@RequestBody String rawBody) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(rawBody, Map.class);
            Object signatureObj = payload.get("signature");
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) payload.get("data");

            if (signatureObj == null || data == null) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Thiếu signature/data"));
            }

            String expectedSignature = signDataObject(data, payosChecksumKey);
            if (!expectedSignature.equalsIgnoreCase(String.valueOf(signatureObj))) {
                LOG.warn("PayOS webhook: chữ ký không hợp lệ, bỏ qua payload");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("success", false, "message", "Invalid signature"));
            }

            Object orderCodeObj = data.get("orderCode");
            if (orderCodeObj == null) {
                return ResponseEntity.ok(Map.of("success", true, "message", "Không có orderCode, bỏ qua"));
            }
            Integer orderId = ((Number) orderCodeObj).intValue();
            Order order = orderRepository.findById(orderId).orElse(null);
            if (order == null) {
                LOG.warn("PayOS webhook: không tìm thấy Order id={}", orderId);
                return ResponseEntity.ok(Map.of("success", true, "message", "Không tìm thấy đơn hàng, bỏ qua"));
            }

            String responseCode = String.valueOf(data.getOrDefault("code", "00"));
            boolean isSuccess = "00".equals(responseCode);

            if (isSuccess && !OrderStatusConstants.PAID.equals(OrderStatusConstants.normalize(order.getPaymentStatus()))) {
                order.setPaymentStatus(OrderStatusConstants.PAID);
                order.setPaymentMethod(OrderStatusConstants.PAYOS);
                order.setUpdatedAt(Instant.now());
                orderRepository.save(order);

                PaymentLog log = new PaymentLog();
                log.setOrderID(order);
                log.setTransactionReference(String.valueOf(data.getOrDefault("reference", data.getOrDefault("paymentLinkId", "N/A"))));
                log.setGatewayName("PayOS");
                Object amountObj = data.get("amount");
                log.setAmount(amountObj != null ? BigDecimal.valueOf(((Number) amountObj).doubleValue()) : BigDecimal.ZERO);
                log.setResponseCode(responseCode);
                log.setPayload(rawBody);
                log.setCreatedAt(Instant.now());
                paymentLogRepository.save(log);

                OrderStatusUpdateDTO wsEvent = new OrderStatusUpdateDTO(
                        order.getId(), order.getOrderCode(), order.getOrderStatus(), "Đơn hàng đã thanh toán qua PayOS", Instant.now());
                messagingTemplate.convertAndSend("/topic/branch/" + order.getBranchID().getId() + "/order-updates", wsEvent);
                messagingTemplate.convertAndSend("/topic/order/" + order.getId(), wsEvent);
            }

            return ResponseEntity.ok(Map.of("success", true, "message", "OK"));
        } catch (Exception e) {
            LOG.error("Lỗi xử lý PayOS webhook: {}", e.getMessage(), e);
            // Trả 200 để PayOS không lặp lại retry vô hạn cho payload không parse được.
            return ResponseEntity.ok(Map.of("success", false, "message", "Lỗi xử lý webhook: " + e.getMessage()));
        }
    }

    /** Ký HMAC-SHA256 trên chuỗi key=value (sort key alphabet) của object data — chuẩn PayOS webhook. */
    private String signDataObject(Map<String, Object> data, String key) {
        List<String> sortedKeys = new ArrayList<>(data.keySet());
        Collections.sort(sortedKeys);
        StringBuilder sb = new StringBuilder();
        for (String k : sortedKeys) {
            if (sb.length() > 0) sb.append('&');
            Object v = data.get(k);
            sb.append(k).append('=').append(v == null ? "" : String.valueOf(v));
        }
        return hmacSha256(sb.toString(), key);
    }

    private String hmacSha256(String data, String key) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            hmac.init(secretKey);
            byte[] hash = hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Lỗi tính HMAC SHA256", e);
        }
    }
}
