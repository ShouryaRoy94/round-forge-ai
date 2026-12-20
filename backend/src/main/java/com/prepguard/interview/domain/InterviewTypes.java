package com.prepguard.interview.domain;

public final class InterviewTypes {
    private InterviewTypes() {}

    public enum Mode {
        TECHNICAL, SYSTEM_DESIGN, BEHAVIORAL, PROJECT_DEEP_DIVE, MIXED
    }

    public enum Difficulty { JUNIOR, MID, SENIOR, STAFF }

    public enum Persona {
        SUPPORTIVE_MENTOR, STRICT_BAR_RAISER, HIRING_MANAGER
    }

    public enum HireSignal { STRONG_HIRE, HIRE, LEAN_HIRE, NO_HIRE }

    public enum Status {
        DRAFT, INTAKE_PARSED, BLUEPRINT_READY, IN_PROGRESS, EVALUATING,
        COMPLETED, FAILED, ABANDONED
    }

    public enum TurnRole { CANDIDATE, INTERVIEWER }
}
