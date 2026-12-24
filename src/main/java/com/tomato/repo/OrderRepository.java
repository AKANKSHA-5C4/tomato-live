package com.tomato.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tomato.model.Order;

public interface OrderRepository extends JpaRepository<Order, String> {
    Optional<Order> findByIdempotencyKey(String key);
}