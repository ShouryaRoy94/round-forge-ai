package com.prepguard.interview.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InterviewDecision(
    @NotBlank @Size(max = 1200) String response,
    boolean followUp,
    boolean advanceTopic,
    InterviewTypes.Difficulty nextDifficulty
) {}
