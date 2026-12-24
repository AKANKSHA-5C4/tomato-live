package com.tomato.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DocsController {

    // GET /docs - OpenAPI-style docs (no extra dependency needed)
    @GetMapping("/docs")
    public Map<String, Object> docs() {
        return Map.of(
            "title", "Tomato Live API",
            "version", "1.0",
            "endpoints", List.of(
                Map.of("method", "POST", "path", "/api/auth/register", "desc", "Register customer/restaurant/rider/admin, returns JWT"),
                Map.of("method", "POST", "path", "/api/auth/login", "desc", "Login, returns JWT"),
                Map.of("method", "POST", "path", "/api/orders", "desc", "Create order. Header: Idempotency-Key"),
                Map.of("method", "GET", "path", "/api/orders/{id}", "desc", "Get order by id"),
                Map.of("method", "POST", "path", "/api/orders/{id}/status", "desc", "Update status: PLACED->ACCEPTED->READY->PICKED_UP->DELIVERED, CANCELLED rules"),
                Map.of("method", "GET", "path", "/api/orders/{id}/track", "desc", "SSE live tracking - rider location + ETA"),
                Map.of("method", "POST", "path", "/api/riders/{id}/location", "desc", "Rider location ping {lat,lng}"),
                Map.of("method", "GET", "path", "/api/riders/{id}/offers", "desc", "List offers for rider"),
                Map.of("method", "POST", "path", "/api/riders/{id}/offers/{offerId}/accept", "desc", "Accept offer within 30s"),
                Map.of("method", "POST", "path", "/api/payments/webhook", "desc", "Payment webhook. Header: X-Signature t=...,v1=HMAC"),
                Map.of("method", "POST", "path", "/api/support/ask", "desc", "AI support - where is my order? why late? Grounded answers"),
                Map.of("method", "POST", "path", "/api/eval/actors", "desc", "Test hook - create riders/restaurants/customers. Env: EVAL_ENABLED=true")
            )
        );
    }

    @GetMapping("/")
    public Map<String, Object> home() {
        return Map.of("service", "Tomato Live", "status", "running", "docs", "/docs");
    }
}