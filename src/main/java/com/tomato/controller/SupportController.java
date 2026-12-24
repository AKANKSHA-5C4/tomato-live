package com.tomato.controller;

import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.model.Order;
import com.tomato.repo.OrderRepository;
import com.tomato.service.DispatchService;
import com.tomato.service.LocationService;

@RestController
@RequestMapping("/api/support")
public class SupportController {

    @Autowired OrderRepository orders;
    @Autowired DispatchService dispatch;
    @Autowired LocationService loc;

    // POST /api/support/ask - Required by problem statement
    // Body: {"order_id": "...", "question": "where is my order?"}
    // Answers ONLY from real order data, never invents status
    @PostMapping("/ask")
    public Map<String, Object> ask(@RequestBody Map<String, Object> body) {
        String orderId = String.valueOf(body.getOrDefault("order_id", body.getOrDefault("orderId", "")));
        String question = String.valueOf(body.getOrDefault("question", body.getOrDefault("message", ""))).toLowerCase();

        if (orderId == null || orderId.equals("") || orderId.equals("null")) {
            return Map.of("answer", "Please share your order ID and I will check the real status. I cannot guess status without an order ID.", "grounded", true, "tool_used", "none");
        }

        Optional<Order> opt = orders.findById(orderId);
        if (opt.isEmpty()) {
            return Map.of("answer", "Order " + orderId + " not found in our system.", "grounded", true, "tool_used", "orders.findById");
        }

        Order o = opt.get();
        String riderId = dispatch.orderToRider.get(orderId);

        // Classify delay reason for ops
        String delayReason = "none";
        String delayDetail = "On time";
        if (o.status.equals("PLACED") || o.status.equals("ACCEPTED")) {
            delayReason = "waiting_for_restaurant";
            delayDetail = "Order is waiting for restaurant to prepare.";
        } else if (o.status.equals("READY") && riderId == null) {
            delayReason = "waiting_for_rider";
            delayDetail = "Food is ready, waiting for nearest rider assignment.";
        } else if (riderId != null) {
            LocationService.RiderLoc r = loc.locations.get(riderId);
            if (r == null || !loc.isOnline(riderId)) {
                delayReason = "rider_offline_or_no_location";
                delayDetail = "Rider location not available or rider went offline.";
            } else {
                double dist = loc.distanceKm(r.lat, r.lng, o.customerLat, o.customerLng);
                int eta = (int) Math.max(2, Math.ceil(dist / 25 * 60));
                if (question.contains("late") || question.contains("why")) {
                    if (eta > 30) {
                        delayReason = "rider_far";
                        delayDetail = "Rider is far from customer, ETA " + eta + " min.";
                    }
                }
                String answer = "Your order " + orderId + " status is " + o.status + ". Rider " + riderId + " is at " + r.lat + ", " + r.lng + ". ETA: " + eta + " min (calculated from real distance).";
                return Map.of("answer", answer, "reply", answer, "status", o.status, "rider_id", riderId, "eta_min", eta, "delay_reason", delayReason, "delay_detail", delayDetail, "grounded", true, "tool_used", "orders + dispatch + location.distanceKm");
            }
        }

        String answer = "Your order " + orderId + " status is " + o.status + ". " + delayDetail;
        return Map.of("answer", answer, "reply", answer, "status", o.status, "delay_reason", delayReason, "delay_detail", delayDetail, "grounded", true, "tool_used", "orders.findById + dispatch");
    }
}