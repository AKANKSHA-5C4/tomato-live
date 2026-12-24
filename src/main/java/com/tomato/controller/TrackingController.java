package com.tomato.controller;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.tomato.model.Order;
import com.tomato.repo.OrderRepository;
import com.tomato.service.DispatchService;
import com.tomato.service.LocationService;

@RestController
@RequestMapping("/api/orders")
public class TrackingController {

    @Autowired LocationService loc;
    @Autowired DispatchService dispatch;
    @Autowired OrderRepository orders;

    @GetMapping(value = "/{id}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter track(@PathVariable String id) {
        SseEmitter emitter = new SseEmitter(60000L);
        var scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(() -> {
            try {
                Order o = orders.findById(id).orElse(null);
                if (o == null) {
                    emitter.send(SseEmitter.event().name("error").data("{\"error\":\"order_not_found\"}"));
                    return;
                }
                String riderId = dispatch.orderToRider.get(id);
                String event;
                if (riderId == null) {
                    event = "{\"order_id\":\"" + id + "\",\"status\":\"" + o.status + "\",\"eta_min\":null,\"eta_minutes\":null}";
                } else {
                    LocationService.RiderLoc r = loc.locations.get(riderId);
                    if (r == null || !loc.isOnline(riderId)) {
                        event = "{\"order_id\":\"" + id + "\",\"rider_id\":\"" + riderId + "\",\"status\":\"" + o.status + "\"}";
                    } else {
                        double dist = loc.distanceKm(r.lat, r.lng, o.customerLat, o.customerLng);
                        int eta = (int) Math.max(1, Math.ceil(dist / 25 * 60));
                        event = "{\"order_id\":\"" + id + "\",\"rider_id\":\"" + riderId + "\",\"lat\":" + r.lat + ",\"lng\":" + r.lng + ",\"rider_lat\":" + r.lat + ",\"rider_lng\":" + r.lng + ",\"eta_min\":" + eta + ",\"eta_minutes\":" + eta + ",\"status\":\"" + o.status + "\"}";
                    }
                }
                emitter.send(SseEmitter.event().name("location").data(event));
            } catch (Exception e) {
                emitter.complete();
                scheduler.shutdown();
            }
        }, 0, 2, TimeUnit.SECONDS);
        emitter.onCompletion(scheduler::shutdown);
        emitter.onTimeout(scheduler::shutdown);
        return emitter;
    }
}