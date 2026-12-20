package com.prepguard.interview.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record EvaluationReport(
    UUID sessionId,
    @Min(0) @Max(100) int overallScore,
    @NotNull InterviewTypes.HireSignal hireSignal,
    @NotNull @Valid DimensionScores dimensionScores,
    @NotNull @Size(max = 60) List<@Valid QuestionFeedback> questionFeedback,
    @NotNull @Size(max = 100) List<@Valid StudyItem> studyChecklist,
    @NotNull @Size(max = 50) List<@NotBlank @Size(max = 300) String> recurringGaps
) {
    public record DimensionScores(
        @Min(0) @Max(100) int technicalDepth,
        @Min(0) @Max(100) int problemSolving,
        @Min(0) @Max(100) int communicationClarity,
        @Min(0) @Max(100) int jdAlignment
    ) {}

    public record QuestionFeedback(
        @PositiveOrZero int turnIndex,
        @NotBlank String topic,
        @NotBlank String candidateAnswer,
        @NotNull List<@NotBlank String> strengths,
        @NotNull List<@NotBlank String> missingPoints,
        @Min(0) int hintsUsed,
        @NotBlank String idealAnswer
    ) {}

    public record StudyItem(
        @NotBlank String id,
        @NotBlank String topic,
        @NotBlank String action,
        boolean completed
    ) {}
}
