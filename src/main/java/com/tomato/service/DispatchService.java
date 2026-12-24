package com.tomato.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.tomato.repo.OrderRepository;

import jakarta.annotation.PostConstruct;

@Service
public class DispatchService {

    @Autowired LocationService loc;
    @Autowired OrderRepository orders;

    public Map<String, Integer> riderLoad = new ConcurrentHashMap<>();
    public int MAX_CAPACITY = 2;

    public static class Offer {
        public String offerId;
        public String orderId;
        public String riderId;
        public long expiresAt;
        public String status = "PENDING";
        public double restLat;
        public double restLng;
    }

    public Map<String, Offer> offers = new ConcurrentHashMap<>();
    public Map<String, String> orderToRider = new ConcurrentHashMap<>();

    // ===== ASYNC QUEUE - HTTP request lopala dispatch cheyam =====
    public static class DispatchJob {
        public String orderId; public double restLat; public double restLng;
        public DispatchJob(String orderId, double lat, double lng) {
            this.orderId = orderId; this.restLat = lat; this.restLng = lng;
        }
    }
    public BlockingQueue<DispatchJob> queue = new LinkedBlockingQueue<>();

    // Controller calls this only - returns immediately, no blocking
    public void enqueue(String orderId, double lat, double lng) {
        queue.offer(new DispatchJob(orderId, lat, lng));
    }

    // Background worker - queue nundi jobs teesukuni dispatch chesthundi
    @PostConstruct
    public void startWorker() {
        Thread worker = new Thread(() -> {
            while (true) {
                try {
                    DispatchJob job = queue.take(); // wait until job arrives
                    createOffer(job.orderId, job.restLat, job.restLng);
                } catch (Exception e) { e.printStackTrace(); }
            }
        });
        worker.setDaemon(true);
        worker.setName("dispatch-worker");
        worker.start();
    }

    public synchronized Offer createOffer(String orderId, double restLat, double restLng) {
        for (Offer o : new ArrayList<>(offers.values())) {
            if (o.status.equals("PENDING") && System.currentTimeMillis() > o.expiresAt) {
                expireOffer(o);
            }
        }
        if (orderToRider.containsKey(orderId)) return null;
        for (Offer o : offers.values()) {
            if (o.orderId.equals(orderId) && o.status.equals("PENDING")
                    && System.currentTimeMillis() <= o.expiresAt) return o;
        }
        String riderId = findNearestAvailable(restLat, restLng, orderId);
        if (riderId == null) {
            Thread retry = new Thread(() -> {
                try { Thread.sleep(5000); } catch (Exception e) {}
                orders.findById(orderId).ifPresent(ord -> {
                    if ("READY".equals(ord.status) && !orderToRider.containsKey(orderId))
                        enqueue(orderId, restLat, restLng);
                });
            });
            retry.setDaemon(true);
            retry.start();
            return null;
        }

        Offer o = new Offer();
        o.offerId = UUID.randomUUID().toString();
        o.orderId = orderId;
        o.riderId = riderId;
        o.restLat = restLat;
        o.restLng = restLng;
        o.expiresAt = System.currentTimeMillis() + 30000;
        o.status = "PENDING";
        offers.put(o.offerId, o);
        riderLoad.put(riderId, riderLoad.getOrDefault(riderId, 0) + 1);
        return o;
    }

    private String findNearestAvailable(double lat, double lng, String orderId) {
        Set<String> alreadyTried = new HashSet<>();
        for (Offer o : offers.values()) {
            if (o.orderId.equals(orderId) && !o.status.equals("ACCEPTED")) alreadyTried.add(o.riderId);
        }
        String best = findNearest(lat, lng, alreadyTried);
        if (best != null) return best;
        Set<String> accepted = new HashSet<>();
        for (Offer o : offers.values()) {
            if (o.orderId.equals(orderId) && o.status.equals("ACCEPTED")) accepted.add(o.riderId);
        }
        return findNearest(lat, lng, accepted);
    }

    private String findNearest(double lat, double lng, Set<String> skip) {
        String best = null;
        double bestDist = 999999;
        for (Map.Entry<String, LocationService.RiderLoc> e : loc.locations.entrySet()) {
            String rid = e.getKey();
            if (!loc.isOnline(rid)) continue;
            if (skip.contains(rid)) continue;
            if (riderLoad.getOrDefault(rid, 0) >= MAX_CAPACITY) continue;
            double d = loc.distanceKm(lat, lng, e.getValue().lat, e.getValue().lng);
            if (d < bestDist) { bestDist = d; best = rid; }
        }
        return best;
    }

    @Scheduled(fixedRate = 5000)
    public void autoRetryExpired() {
        for (Offer o : new ArrayList<>(offers.values())) {
            if (o.status.equals("PENDING") && System.currentTimeMillis() > o.expiresAt) {
                expireOffer(o);
                createOffer(o.orderId, o.restLat, o.restLng);
            }
        }
    }

    private void expireOffer(Offer o) {
        o.status = "EXPIRED";
        riderLoad.put(o.riderId, Math.max(0, riderLoad.getOrDefault(o.riderId, 1) - 1));
    }

    public synchronized boolean accept(String offerId, String riderId) {
        Offer o = offers.get(offerId);
        if (o == null) return false;
        if (!o.riderId.equals(riderId)) return false;
        if (!o.status.equals("PENDING")) return false;
        if (System.currentTimeMillis() > o.expiresAt) {
            expireOffer(o);
            createOffer(o.orderId, o.restLat, o.restLng);
            return false;
        }
        if (orderToRider.containsKey(o.orderId)) return false;
        o.status = "ACCEPTED";
        orderToRider.put(o.orderId, riderId);
        orders.findById(o.orderId).ifPresent(ord -> { ord.riderId = riderId; orders.save(ord); });
        return true;
    }

    public synchronized void reject(String offerId, String riderId) {
        Offer o = offers.get(offerId);
        if (o != null && o.riderId.equals(riderId) && o.status.equals("PENDING")) {
            expireOffer(o);
            createOffer(o.orderId, o.restLat, o.restLng);
        }
    }
}