package com.prepguard.interview.application;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class RequestRateLimiter {
    private final Map<String, Window> windows = new HashMap<>();
    private long lastCleanup;

    public synchronized void check(UUID userId, String action, int limit, long windowSeconds) {
        check(userId + ":" + action, limit, windowSeconds);
    }

    public synchronized void check(String key, int limit, long windowSeconds) {
        long now = Instant.now().getEpochSecond();
        Window current = windows.get(key);
        if (current == null || now - current.startedAt() >= windowSeconds) {
            windows.put(key, new Window(now, 1));
        } else if (current.count() >= limit) {
            throw new RateLimitExceededException();
        } else {
            windows.put(key, new Window(current.startedAt(), current.count() + 1));
        }
        if (now - lastCleanup > 300) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() > 600);
            lastCleanup = now;
        }
    }

    private record Window(long startedAt, int count) {}
}
