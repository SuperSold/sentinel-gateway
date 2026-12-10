package com.mubashir.springbootlearning.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientRateLimiterTest {
    @Test
    void concurrentCallsCannotExceedTheConfiguredWindowLimit() throws Exception {
        ClientRateLimiter limiter = new ClientRateLimiter();
        int calls = 32;
        var pool = Executors.newFixedThreadPool(calls);
        var ready = new CountDownLatch(calls);
        var start = new CountDownLatch(1);
        try {
            List<java.util.concurrent.Future<Boolean>> results = java.util.stream.IntStream.range(0, calls)
                    .mapToObj(index -> pool.submit(() -> {
                        ready.countDown();
                        start.await();
                        return limiter.tryAcquire("api-1:client-1", 7).allowed();
                    })).toList();
            ready.await();
            start.countDown();
            long allowed = 0;
            for (var result : results) if (result.get()) allowed++;
            assertEquals(7, allowed);
            assertTrue(limiter.tryAcquire("api-2:client-1", 1).allowed());
        } finally {
            pool.shutdownNow();
        }
    }
}
