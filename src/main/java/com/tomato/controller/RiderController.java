package com.tomato.controller;

import com.tomato.service.DispatchService;
import com.tomato.service.LocationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/riders")
public class RiderController {

    @Autowired LocationService loc;
    @Autowired DispatchService dispatch;

    // POST /api/riders/:id/location
    @PostMapping("/{id}/location")
    public Map<String, Object> updateLocation(@PathVariable String id, @RequestBody Map<String, Object> body) {
        double lat = Double.parseDouble(String.valueOf(body.get("lat")));
        double lng = Double.parseDouble(String.valueOf(body.get("lng")));
        loc.update(id, lat, lng);
        return Map.of("riderId", id, "online", true, "lat", lat, "lng", lng);
    }

    // GET /api/riders/:id/offers -> STATEMENT FORMAT: {"offers": [{"offer_id","order_id"}]}
    @GetMapping("/{id}/offers")
    public Map<String, Object> getOffers(@PathVariable String id) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (DispatchService.Offer o : dispatch.offers.values()) {
            if (o.riderId.equals(id) && o.status.equals("PENDING") && System.currentTimeMillis() < o.expiresAt) {
                list.add(Map.of("offer_id", o.offerId, "order_id", o.orderId));
            }
        }
        return Map.of("offers", list);
    }

    // POST /api/riders/:id/offers/:offerId/accept -> STATEMENT ENDPOINT
    @PostMapping("/{id}/offers/{offerId}/accept")
    public Map<String, Object> acceptOffer(@PathVariable String id, @PathVariable String offerId) {
        boolean ok = dispatch.accept(offerId, id);
        if (!ok) return Map.of("accepted", false, "reason", "EXPIRED_OR_INVALID - offer moved to next rider");
        return Map.of("accepted", true, "offer_id", offerId, "rider_id", id);
    }
}