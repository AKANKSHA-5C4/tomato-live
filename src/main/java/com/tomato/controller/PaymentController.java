package com.tomato.controller;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomato.model.Order;
import com.tomato.repo.OrderRepository;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    @Autowired OrderRepository orders;

    @Value("${WEBHOOK_SECRET:}")
    public String WEBHOOK_SECRET;

    public static Set<String> processedIds = ConcurrentHashMap.newKeySet();
    public static Set<String> paidOrders = ConcurrentHashMap.newKeySet();

    private String hmacHex(String secret, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    @PostMapping("/webhook")
    public ResponseEntity<Map<String, Object>> webhook(
            @RequestHeader(value = "X-Signature", required = false) String sigHeader,
            @RequestBody String rawBody) {
        try {
            if (sigHeader == null) return ResponseEntity.status(401).body(Map.of("error", "missing_signature"));

            String t = null, v1 = null;
            for (String part : sigHeader.split(",")) {
                part = part.trim();
                if (part.startsWith("t=")) t = part.substring(2);
                if (part.startsWith("v1=")) v1 = part.substring(3);
            }
            if (t == null || v1 == null) return ResponseEntity.status(401).body(Map.of("error", "invalid_signature_format"));

            long ts = Long.parseLong(t);
            long now = System.currentTimeMillis() / 1000;
            if (Math.abs(now - ts) > 300) return ResponseEntity.status(401).body(Map.of("error", "timestamp_too_old"));

            String expected = hmacHex(WEBHOOK_SECRET, t + "." + rawBody);
            if (!expected.equalsIgnoreCase(v1)) return ResponseEntity.status(401).body(Map.of("error", "invalid_signature"));

            ObjectMapper mapper = new ObjectMapper();
            Map<String, Object> body = mapper.readValue(rawBody, Map.class);
            String eventId = String.valueOf(body.get("id"));
            String type = String.valueOf(body.get("type"));

            if (processedIds.contains(eventId)) {
                return ResponseEntity.ok(Map.of("status", "already_processed", "id", eventId));
            }

            if (!"payment.succeeded".equals(type)) {
                return ResponseEntity.ok(Map.of("status", "ignored", "type", type));
            }

            Map<String, Object> data = (Map<String, Object>) body.get("data");
            String orderId = String.valueOf(data.get("order_id"));

            Optional<Order> opt = orders.findById(orderId);
            if (opt.isEmpty()) return ResponseEntity.status(404).body(Map.of("error", "order_not_found"));

            Order o = opt.get();
            o.paymentStatus = "PAID";
            orders.save(o);

            processedIds.add(eventId);
            paidOrders.add(orderId);

            return ResponseEntity.ok(Map.of("status", "ok", "order_id", orderId, "paid", true));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        }
    }
}