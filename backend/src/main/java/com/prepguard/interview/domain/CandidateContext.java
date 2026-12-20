package com.prepguard.interview.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record CandidateContext(
    @NotNull @Size(max = 100) List<@NotBlank @Size(max = 120) String> extractedSkills,
    @NotNull @Size(max = 30) List<@Valid ClaimedProject> claimedProjects,
    @NotNull @PositiveOrZero BigDecimal yearsExperience,
    @NotNull @Size(max = 50) List<@Valid SkillGap> skillGaps,
    @NotNull @Size(max = 50) List<@Valid ResumeProbe> resumeProbes
) {
    public record ClaimedProject(
        @NotBlank String name,
        @NotBlank String description,
        @NotNull List<@NotBlank String> claimedMetrics,
        @NotNull List<@NotBlank String> technologies
    ) {}

    public record SkillGap(
        @NotBlank String skill,
        @NotBlank String jobRequirement,
        String resumeEvidence,
        @NotBlank String gapDescription
    ) {}

    public record ResumeProbe(
        @NotBlank String resumeBullet,
        @NotBlank String probeObjective
    ) {}
}
