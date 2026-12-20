package com.prepguard.interview.persistence;

import com.prepguard.interview.domain.CandidateContext;
import com.prepguard.interview.domain.InterviewBlueprint;
import com.prepguard.interview.domain.InterviewTypes;
import com.prepguard.interview.domain.SessionStateTracker;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.Duration;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "interview_sessions")
public class InterviewSessionEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private InterviewTypes.Status status;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 24)
    private InterviewTypes.Mode mode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InterviewTypes.Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InterviewTypes.Persona persona;

    @Column(name = "target_duration_min", nullable = false)
    private int durationMinutes;

    @Column(name = "resume_text", nullable = false, columnDefinition = "text")
    private String resumeText;

    @Column(name = "jd_text", nullable = false, columnDefinition = "text")
    private String jobDescription;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "candidate_context", columnDefinition = "jsonb")
    private CandidateContext candidateContext;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private InterviewBlueprint blueprint;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "state_tracker", nullable = false, columnDefinition = "jsonb")
    private SessionStateTracker state;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected InterviewSessionEntity() {}

    public InterviewSessionEntity(
        UUID userId,
        String title,
        InterviewTypes.Mode mode,
        InterviewTypes.Difficulty difficulty,
        InterviewTypes.Persona persona,
        int durationMinutes,
        String resumeText,
        String jobDescription
    ) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.title = title;
        this.status = InterviewTypes.Status.DRAFT;
        this.mode = mode;
        this.difficulty = difficulty;
        this.persona = persona;
        this.durationMinutes = durationMinutes;
        this.resumeText = resumeText;
        this.jobDescription = jobDescription;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
        this.state = new SessionStateTracker(
            0, 0, 0, 2, 0, difficulty, 0, 0, false, null, null
        );
    }

    public void setParsedContext(CandidateContext context) {
        this.candidateContext = context;
        this.status = InterviewTypes.Status.INTAKE_PARSED;
        touch();
    }

    public void setContext(CandidateContext context) {
        this.candidateContext = context;
        touch();
    }

    public void setBlueprint(InterviewBlueprint value) {
        this.blueprint = value;
        this.status = InterviewTypes.Status.BLUEPRINT_READY;
        this.state = new SessionStateTracker(
            0, 0, 0, value.maxFollowUpsPerTopic(), 0, difficulty, 0, 0, false, null, null
        );
        touch();
    }

    public void start() {
        this.status = InterviewTypes.Status.IN_PROGRESS;
        this.startedAt = Instant.now();
        this.state = new SessionStateTracker(
            this.state.currentTopicIndex(), this.state.questionsAskedInTopic(),
            this.state.followUpCount(), this.state.maxFollowUpsPerTopic(),
            this.state.hintsUsed(), this.state.difficultyLevel(), this.state.turnCount(),
            this.state.elapsedSeconds(), false, null, this.startedAt
        );
        touch();
    }

    public void setState(SessionStateTracker value) {
        this.state = value;
        touch();
    }

    public void setStatus(InterviewTypes.Status value) {
        this.status = value;
        touch();
    }

    public void finish() {
        long elapsed = state.elapsedSeconds();
        if (state.activeSince() != null) {
            elapsed += Duration.between(state.activeSince(), Instant.now()).toSeconds();
        }
        this.state = new SessionStateTracker(
            state.currentTopicIndex(), state.questionsAskedInTopic(), state.followUpCount(),
            state.maxFollowUpsPerTopic(), state.hintsUsed(), state.difficultyLevel(),
            state.turnCount(), elapsed, false, null, null
        );
        this.status = InterviewTypes.Status.EVALUATING;
        this.endedAt = Instant.now();
        touch();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getTitle() { return title; }
    public InterviewTypes.Status getStatus() { return status; }
    public InterviewTypes.Mode getMode() { return mode; }
    public InterviewTypes.Difficulty getDifficulty() { return difficulty; }
    public InterviewTypes.Persona getPersona() { return persona; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getResumeText() { return resumeText; }
    public String getJobDescription() { return jobDescription; }
    public CandidateContext getCandidateContext() { return candidateContext; }
    public InterviewBlueprint getBlueprint() { return blueprint; }
    public SessionStateTracker getState() { return state; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getEndedAt() { return endedAt; }
    public Instant getCreatedAt() { return createdAt; }

    private void touch() {
        this.updatedAt = Instant.now();
    }
}
