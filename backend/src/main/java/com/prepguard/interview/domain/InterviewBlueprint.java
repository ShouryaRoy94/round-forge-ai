package com.prepguard.interview.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import java.util.List;

public record InterviewBlueprint(
    @NotNull @Size(min = 1, max = 20) List<@Valid TopicPlan> orderedTopics,
    @Positive @Max(30) int totalQuestionBudget,
    @Positive @Max(180) int estimatedDurationMinutes,
    @Positive @Max(2) int maxFollowUpsPerTopic
) {
    public record TopicPlan(
        @PositiveOrZero int topicIndex,
        @NotBlank String topic,
        @NotBlank String progressionStage,
        @Positive @Max(30) int questionCount,
        @NotNull InterviewTypes.Difficulty targetDifficulty,
        @NotNull List<@NotBlank String> objectives,
        @NotNull @Valid TopicRubric rubric
    ) {}

    public record TopicRubric(
        @NotNull List<@NotBlank String> strongSignals,
        @NotNull List<@NotBlank String> acceptableSignals,
        @NotNull List<@NotBlank String> weakSignals
    ) {}
}
