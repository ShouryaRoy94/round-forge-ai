package com.prepguard.mcp;

import com.prepguard.interview.domain.CandidateContext;
import com.prepguard.interview.domain.InterviewDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class McpToolContracts {
    private McpToolContracts() {}

    public enum SessionAction { HINT, FOLLOW_UP, ADVANCE }

    public record ResumeParseInput(
        @NotBlank @Size(max = 50000) String resumeText,
        @NotBlank @Size(max = 30000) String jobDescription
    ) {}

    public record DomainRubric(
        String domain,
        List<String> strongSignals,
        List<String> acceptableSignals,
        List<String> weakSignals
    ) {}

    public record DomainRubricInput(@NotBlank @Size(max = 100) String domain) {}

    public record CodeSnippetInput(
        @NotBlank @Size(max = 20000) String code,
        @NotBlank String language
    ) {}

    public record CodeSnippetEvaluation(
        List<String> complexitySignals,
        List<String> edgeCaseChecks,
        String scope
    ) {}

    public record SessionStateUpdateInput(
        @NotNull UUID sessionId,
        @NotNull SessionAction action
    ) {}

    public record ResumeParseOutput(CandidateContext candidateContext) {}

    public record SessionStateOutput(InterviewDtos.SessionResponse session) {}
}
