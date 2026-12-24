package com.tomato.controller;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.util.JwtUtil;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @Autowired JwtUtil jwt;

    // POST /api/auth/login {"userId":"CUST-1","role":"CUSTOMER"} -> {"token","userId","role"}
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        String userId = body.getOrDefault("userId", "USER-1");
        String role = body.getOrDefault("role", "CUSTOMER").toUpperCase();
        if (!role.matches("CUSTOMER|RESTAURANT|RIDER|ADMIN")) {
            throw new RuntimeException("Invalid role. Must be CUSTOMER, RESTAURANT, RIDER or ADMIN");
        }
        String token = jwt.createToken(userId, role);
        return Map.of("token", token, "userId", userId, "role", role, "token_type", "Bearer");
    }
}