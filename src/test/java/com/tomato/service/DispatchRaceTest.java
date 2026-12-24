package com.tomato.service;
import com.tomato.repo.OrderRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.*;

class DispatchRaceTest {
    DispatchService dispatchWithRiders(int riders) {
        DispatchService d = new DispatchService();
        d.loc = new LocationService();
        d.orders = mock(OrderRepository.class);
        when(d.orders.findById(anyString())).thenReturn(Optional.empty());
        for (int i = 1; i <= riders; i++)
            d.loc.update("RIDER-" + i, 17.385 + i * 0.001, 78.4867);
        return d;
    }

    @Test void parallelAcceptOnlyOneWins() throws Exception {
        DispatchService d = dispatchWithRiders(1);
        var offer = d.createOffer("ORDER-1", 17.385, 78.4867);
        assertNotNull(offer);
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < 20; i++)
            results.add(pool.submit(() -> d.accept(offer.offerId, offer.riderId)));
        long wins = 0;
        for (var r : results) if (r.get()) wins++;
        pool.shutdown();
        assertEquals(1, wins);
        assertEquals(1, d.orderToRider.size());
    }

    @Test void duplicateDispatchCreatesOnePendingOffer() throws Exception {
        DispatchService d = dispatchWithRiders(5);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<?>> jobs = new ArrayList<>();
        for (int i = 0; i < 10; i++)
            jobs.add(pool.submit(() -> d.createOffer("ORDER-2", 17.385, 78.4867)));
        for (var j : jobs) j.get();
        pool.shutdown();
        long pending = d.offers.values().stream()
            .filter(o -> o.orderId.equals("ORDER-2") && o.status.equals("PENDING")).count();
        assertEquals(1, pending);
    }

    @Test void riderNeverExceedsCapacity() {
        DispatchService d = dispatchWithRiders(1);
        assertNotNull(d.createOffer("ORDER-3", 17.385, 78.4867));
        assertNotNull(d.createOffer("ORDER-4", 17.385, 78.4867));
        assertNull(d.createOffer("ORDER-5", 17.385, 78.4867));
        assertTrue(d.riderLoad.get("RIDER-1") <= 2);
    }
}
