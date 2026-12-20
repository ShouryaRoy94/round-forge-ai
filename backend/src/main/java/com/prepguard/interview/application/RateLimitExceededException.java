package com.prepguard.interview.application;

public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException() {
        super("Request rate limit exceeded");
    }
}
