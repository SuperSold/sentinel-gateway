package com.mubashir.springbootlearning.service;

import org.springframework.stereotype.Service;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class ClientRateLimiter {
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong checks = new AtomicLong();
    private final Clock clock = Clock.systemUTC();

    public Decision tryAcquire(String key, int limitPerMinute) {
        long now = clock.millis();
        Decision[] acquired = new Decision[1];
        buckets.compute(key, (ignored, bucket) -> {
            if (bucket == null || bucket.expired(now - 120_000)) bucket = new Bucket();
            acquired[0] = bucket.acquire(now, limitPerMinute);
            return bucket;
        });
        if ((checks.incrementAndGet() & 4095) == 0) {
            long cutoff = now - 120_000;
            buckets.forEach((bucketKey, ignored) -> buckets.computeIfPresent(bucketKey,
                    (unused, bucket) -> bucket.expired(cutoff) ? null : bucket));
        }
        return acquired[0];
    }

    private static final class Bucket {
        private final ArrayDeque<Long> timestamps = new ArrayDeque<>();
        private volatile long lastSeen;
        synchronized Decision acquire(long now, int limit) {
            lastSeen = now;
            long cutoff = now - 60_000;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) timestamps.removeFirst();
            if (timestamps.size() >= limit) {
                long retrySeconds = Math.max(1, (timestamps.peekFirst() + 60_000 - now + 999) / 1000);
                return new Decision(false, retrySeconds, 0);
            }
            timestamps.addLast(now);
            return new Decision(true, 0, Math.max(0, limit - timestamps.size()));
        }
        synchronized boolean expired(long cutoff) { return lastSeen < cutoff; }
    }

    public record Decision(boolean allowed, long retryAfterSeconds, int remaining) {}
}
