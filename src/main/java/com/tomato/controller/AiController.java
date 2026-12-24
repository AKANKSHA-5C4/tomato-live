package com.tomato.controller;

import com.tomato.service.DispatchService;
import com.tomato.service.LocationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.regex.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    @Autowired DispatchService dispatch;
    @Autowired LocationService loc;

    // POST /api/ai/chat
    // Rule: Only return real data from DB / Services. Never hallucinate prices or ETAs.
    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Map<String, String> body) {
        String raw = body.getOrDefault("message", body.getOrDefault("question", ""));
        String msg = raw.toLowerCase();
        String orderId = body.getOrDefault("orderId", body.getOrDefault("order_id", extractOrderId(raw)));
        if (msg.isEmpty() && orderId != null) msg = "where is my order";

        // 1. Order status / tracking - TOOL CALL: DispatchService + LocationService
        if (msg.contains("status") || msg.contains("where") || msg.contains("track") || msg.contains("order")) {
            if (orderId == null) {
                return Map.of("reply", "Please share your order ID and I will check the real status. I cannot guess status without an order ID.", "tool_used", "none", "grounded", true);
            }
            String riderId = dispatch.orderToRider.get(orderId);
            if (riderId == null) {
                return Map.of("reply", "Order " + orderId + " has no rider assigned yet. Status: Waiting for rider.", "tool_used", "dispatch.orderToRider", "grounded", true);
            }
            LocationService.RiderLoc r = loc.locations.get(riderId);
            if (r == null) {
                return Map.of("reply", "Order " + orderId + " is assigned to rider " + riderId + ", but rider location has not arrived yet.", "tool_used", "dispatch + location", "grounded", true);
            }
            double dist = loc.distanceKm(r.lat, r.lng, 17.40, 78.50);
            int eta = (int) Math.max(2, Math.ceil(dist / 25 * 60));
            return Map.of("reply", "Your order is with rider " + riderId + ". Rider location: " + r.lat + ", " + r.lng + ". Estimated ETA: " + eta + " min (calculated from distance).", "tool_used", "dispatch + location.distanceKm", "grounded", true, "eta_min", eta);
        }

        // 2. Price - HALLUCINATION BLOCKED: do not invent prices
        if (msg.contains("price") || msg.contains("cost") || msg.contains("how much")) {
            return Map.of("reply", "I cannot guess prices. I can only share the real price from the menu. Please tell me the item name and I will check the menu.", "tool_used", "none", "grounded", true);
        }

        // 3. Cancel / Refund - policy only
        if (msg.contains("cancel") || msg.contains("refund")) {
            return Map.of("reply", "Cancel policy: Free cancel before a rider is assigned. After rider assignment, cancel needs restaurant confirmation. Refunds take 3-5 days based on payment status.", "tool_used", "policy", "grounded", true);
        }

        // 4. Default help
        return Map.of("reply", "I am Tamota assistant. I can help with: 1) Order status / tracking (with order ID), 2) Cancel policy, 3) Help. What do you need?", "tool_used", "none", "grounded", true);
    }

    private String extractOrderId(String msg) {
        Matcher m = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matcher(msg);
        return m.find() ? m.group() : null;
    }
}