package com.tomato.config;

import com.tomato.controller.EvalController;
import com.tomato.util.JwtUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired JwtUtil jwt;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**", "/api/eval/**", "/api/payments/**", "/docs", "/docs/**", "/swagger-ui/**", "/v3/api-docs/**", "/error").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
                    String path = req.getRequestURI();
                    if (path.startsWith("/api/auth/") || path.startsWith("/api/eval/") || path.startsWith("/api/payments/") || path.startsWith("/docs") || path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs") || path.equals("/error")) {
                        chain.doFilter(req, res); return;
                    }
                    String auth = req.getHeader("Authorization");
                    if (auth == null || !auth.startsWith("Bearer ")) {
                        res.setStatus(401); res.setContentType("application/json");
                        res.getWriter().write("{\"error\":\"unauthorized\",\"code\":\"MISSING_TOKEN\",\"message\":\"Authorization: Bearer <token> required\"}");
                        return;
                    }
                    String token = auth.substring(7);
                    boolean isEvalToken = token.startsWith("tok_") && (EvalController.riderTokens.containsValue(token) || EvalController.restaurantTokens.containsValue(token) || EvalController.customerTokens.containsValue(token));
                    boolean isJwt = false;
                    String userId = "user";
                    String role = "CUSTOMER";
                    try {
                        isJwt = jwt.isValid(token);
                        if (isJwt) {
                            userId = jwt.getUserId(token);
                            role = jwt.getRole(token);
                        }
                    } catch (Exception e) { isJwt = false; }
                    if (!isEvalToken && !isJwt) {
                        res.setStatus(401); res.setContentType("application/json");
                        res.getWriter().write("{\"error\":\"unauthorized\",\"code\":\"INVALID_TOKEN\",\"message\":\"Invalid or expired token\"}");
                        return;
                    }
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    chain.doFilter(req, res);
                }
            }, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}