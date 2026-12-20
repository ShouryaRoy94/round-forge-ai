package com.prepguard.interview.domain;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record SessionStateTracker(
    @Min(0) int currentTopicIndex,
    @Min(0) int questionsAskedInTopic,
    @Min(0) int followUpCount,
    @Min(0) @Max(2) int maxFollowUpsPerTopic,
    @Min(0) int hintsUsed,
    @NotNull InterviewTypes.Difficulty difficultyLevel,
    @Min(0) int turnCount,
    @Min(0) long elapsedSeconds,
    boolean paused,
    Instant pausedAt,
    Instant activeSince
) {}
