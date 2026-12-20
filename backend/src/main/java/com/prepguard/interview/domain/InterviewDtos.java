package com.prepguard.interview.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class InterviewDtos {
    private InterviewDtos() {}

    public record IntakeRequest(
        @Size(max = 50000) String resumeText,
        @NotBlank @Size(max = 30000) String jobDescription,
        @NotNull InterviewTypes.Mode mode,
        @NotNull InterviewTypes.Difficulty difficulty,
        @NotNull InterviewTypes.Persona persona,
        @Min(5) @Max(180) int durationMinutes,
        @Min(1) @Max(30) int questionBudget
    ) {}

    public record ContextUpdateRequest(@NotNull @Valid CandidateContext context) {}

    public record BlueprintRequest(
        @Min(1) @Max(30) int questionBudget
    ) {}

    public record AnswerRequest(
        @NotBlank @Size(max = 12000) String answer,
        @Size(max = 20000) String codeOrNotes
    ) {}

    public record CodeSnippetRequest(
        @NotBlank @Size(max = 20000) String code,
        @NotBlank @Size(max = 40) String language
    ) {}

    public record SessionResponse(
        UUID id,
        String title,
        InterviewTypes.Status status,
        InterviewTypes.Mode mode,
        InterviewTypes.Difficulty difficulty,
        InterviewTypes.Persona persona,
        int durationMinutes,
        CandidateContext candidateContext,
        InterviewBlueprint blueprint,
        SessionStateTracker state,
        long createdAtEpochMillis
    ) {}

    public record TurnResponse(
        int turnIndex,
        InterviewTypes.TurnRole role,
        String topic,
        String content,
        boolean followUp,
        boolean hint,
        boolean skipped
    ) {}

    public record StreamEvent(String type, String content, Integer turnIndex) {}

    public record SkipResponse(TurnResponse skippedTurn, TurnResponse nextTurn) {}

    public record ChecklistUpdateRequest(boolean completed) {}

    public record ReportStatusResponse(
        InterviewTypes.Status status,
        EvaluationReport report
    ) {}
}
