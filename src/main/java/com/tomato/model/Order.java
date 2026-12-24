package com.tomato.model;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    public String id;

    public String customerId;
    public String restaurantId;
    public String riderId;

    public String status;
    public double total;
    public double restaurantLat;
    public double restaurantLng;
    public double customerLat;
    public double customerLng;
    public String idempotencyKey;
    public String paymentStatus = "PENDING";
    public LocalDateTime createdAt = LocalDateTime.now();
}