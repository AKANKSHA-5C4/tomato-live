package com.tomato.controller;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.model.Order;
import com.tomato.repo.OrderRepository;
import com.tomato.service.DispatchService;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired OrderRepository orders;
    @Autowired DispatchService dispatch;

    private boolean isLegal(String from, String to) {
        if (from.equals("PLACED") && (to.equals("ACCEPTED") || to.equals("CANCELLED"))) return true;
        if (from.equals("ACCEPTED") && (to.equals("READY") || to.equals("CANCELLED"))) return true;
        if (from.equals("READY") && to.equals("PICKED_UP")) return true;
        if (from.equals("PICKED_UP") && to.equals("DELIVERED")) return true;
        return false;
    }

    private String roleOf(String auth) {
        String token = auth == null ? "" : auth.replace("Bearer ", "");
        if (token.startsWith("tok_cust_")) return "CUSTOMER";
        if (token.startsWith("tok_rest_")) return "RESTAURANT";
        if (token.startsWith("tok_rider_")) return "RIDER";
        try {
            String payload = new String(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[1]));
            if (payload.contains("CUSTOMER")) return "CUSTOMER";
            if (payload.contains("RESTAURANT")) return "RESTAURANT";
            if (payload.contains("RIDER")) return "RIDER";
            if (payload.contains("ADMIN")) return "ADMIN";
        } catch (Exception ignored) {}
        return "UNKNOWN";
    }

    @PostMapping
    public Map<String, Object> create(@RequestHeader(value = "Idempotency-Key", required = false) String key,
                                      @RequestBody Map<String, Object> body) {
        if (key != null) {
            Optional<Order> old = orders.findByIdempotencyKey(key);
            if (old.isPresent()) {
                return Map.of("id", old.get().id, "status", old.get().status, "total", old.get().total);
            }
        }
        Order o = new Order();
        o.id = UUID.randomUUID().toString();
        o.customerId = String.valueOf(body.get("customerId"));
        o.restaurantId = String.valueOf(body.get("restaurantId"));
        o.total = Double.parseDouble(String.valueOf(body.getOrDefault("total", 100)));
        o.restaurantLat = Double.parseDouble(String.valueOf(body.getOrDefault("restaurantLat", 17.385)));
        o.restaurantLng = Double.parseDouble(String.valueOf(body.getOrDefault("restaurantLng", 78.4867)));
        o.customerLat = Double.parseDouble(String.valueOf(body.getOrDefault("customerLat", 17.395)));
        o.customerLng = Double.parseDouble(String.valueOf(body.getOrDefault("customerLng", 78.4967)));
        o.status = "PLACED";
        o.idempotencyKey = key;
        o.paymentStatus = "PENDING";
        orders.save(o);
        return Map.of("id", o.id, "status", o.status, "total", o.total, "paymentStatus", o.paymentStatus);
    }

    @GetMapping("/{id}")
    public Order getOne(@PathVariable String id) {
        return orders.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Order not found"));
    }

    @PostMapping("/{id}/status")
    public Map<String, Object> updateStatus(@PathVariable String id, @RequestBody Map<String, String> body,
                                            @RequestHeader(value = "Authorization", required = false) String auth) {
        Order o = orders.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Order not found"));
        String next = body.get("status");
        String role = roleOf(auth);
        boolean allowed = role.equals("ADMIN")
            || (role.equals("RESTAURANT") && (next.equals("ACCEPTED") || next.equals("READY") || next.equals("CANCELLED")))
            || (role.equals("RIDER") && (next.equals("PICKED_UP") || next.equals("DELIVERED")))
            || (role.equals("CUSTOMER") && next.equals("CANCELLED"));
        if (!allowed) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Role " + role + " cannot set " + next);
        }
        if (next.equals("ACCEPTED") && !"PAID".equals(o.paymentStatus)) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Payment not completed");
        }
        if (!isLegal(o.status, next)) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Illegal transition: " + o.status + " -> " + next);
        }
        o.status = next;
        orders.save(o);
        if (next.equals("READY")) {
            dispatch.enqueue(o.id, o.restaurantLat, o.restaurantLng);
        }
        return Map.of("id", o.id, "status", o.status, "total", o.total);
    }
}
