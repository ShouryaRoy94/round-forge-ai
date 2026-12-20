package com.prepguard.interview.application;

public class InterviewNotFoundException extends RuntimeException {
    public InterviewNotFoundException() {
        super("Interview not found");
    }
}
