package com.prepguard.interview.application;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class RequestRateLimiterTest {
    @Test
    void rejectsRequestsOverTheActionSpecificWindowLimit() {
        var limiter = new RequestRateLimiter();
        UUID userId = UUID.randomUUID();

        limiter.check(userId, "hint", 1, 60);
        assertThrows(RateLimitExceededException.class,
            () -> limiter.check(userId, "hint", 1, 60));
        limiter.check(userId, "message", 1, 60);
    }
}
