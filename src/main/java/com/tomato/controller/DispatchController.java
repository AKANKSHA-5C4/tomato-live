package com.tomato.controller;

import com.tomato.service.DispatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/dispatch")
public class DispatchController {

    @Autowired DispatchService dispatch;

    // POST /api/dispatch/:orderId - testing kosam: order READY ayinappudu dispatch trigger
    // Real lo idi OrderService nundi READY ayinappudu auto call avuthundi
    @PostMapping("/{orderId}")
    public Map<String, Object> dispatch(@PathVariable String orderId, @RequestBody Map<String, Object> body) {
        double lat = Double.parseDouble(String.valueOf(body.getOrDefault("lat", 17.385)));
        double lng = Double.parseDouble(String.valueOf(body.getOrDefault("lng", 78.4867)));
        DispatchService.Offer o = dispatch.createOffer(orderId, lat, lng);
        if (o == null) return Map.of("status", "NO_RIDER", "orderId", orderId);
        return Map.of("status", "OFFERED", "orderId", orderId, "riderId", o.riderId, "offer_id", o.offerId, "expiresInSec", 30);
    }
}