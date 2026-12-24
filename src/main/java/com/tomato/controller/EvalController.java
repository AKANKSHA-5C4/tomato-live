package com.tomato.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/eval")
public class EvalController {

    // In-memory actors store - tests use these ids/tokens
    public static Map<String, String> riderTokens = new java.util.concurrent.ConcurrentHashMap<>();
    public static Map<String, String> restaurantTokens = new java.util.concurrent.ConcurrentHashMap<>();
    public static Map<String, String> customerTokens = new java.util.concurrent.ConcurrentHashMap<>();
    public static Map<String, Integer> riderCapacity = new java.util.concurrent.ConcurrentHashMap<>();

    // POST /api/eval/actors
    // Body: {"riders": n, "restaurants": n, "customers": n, "near": {"lat","lng"}, "rider_capacity": 2}
    // Returns: {"riders": [{"id","token","capacity"}], "restaurants": [{"id","token"}], "customers": [{"id","token"}]}
    @PostMapping("/actors")
    public Map<String, Object> createActors(@RequestBody Map<String, Object> body) {
        int nRiders = Integer.parseInt(String.valueOf(body.getOrDefault("riders", 0)));
        int nRestaurants = Integer.parseInt(String.valueOf(body.getOrDefault("restaurants", 0)));
        int nCustomers = Integer.parseInt(String.valueOf(body.getOrDefault("customers", 0)));
        int capacity = Integer.parseInt(String.valueOf(body.getOrDefault("rider_capacity", 2)));

        List<Map<String, Object>> riders = new ArrayList<>();
        for (int i = 0; i < nRiders; i++) {
            String id = "RIDER-" + UUID.randomUUID().toString().substring(0, 8);
            String token = "tok_rider_" + UUID.randomUUID().toString().replace("-", "");
            riderTokens.put(id, token);
            riderCapacity.put(id, capacity);
            riders.add(Map.of("id", id, "token", token, "capacity", capacity));
        }

        List<Map<String, Object>> restaurants = new ArrayList<>();
        for (int i = 0; i < nRestaurants; i++) {
            String id = "REST-" + UUID.randomUUID().toString().substring(0, 8);
            String token = "tok_rest_" + UUID.randomUUID().toString().replace("-", "");
            restaurantTokens.put(id, token);
            restaurants.add(Map.of("id", id, "token", token));
        }

        List<Map<String, Object>> customers = new ArrayList<>();
        for (int i = 0; i < nCustomers; i++) {
            String id = "CUST-" + UUID.randomUUID().toString().substring(0, 8);
            String token = "tok_cust_" + UUID.randomUUID().toString().replace("-", "");
            customerTokens.put(id, token);
            customers.add(Map.of("id", id, "token", token));
        }

        return Map.of("riders", riders, "restaurants", restaurants, "customers", customers);
    }
}