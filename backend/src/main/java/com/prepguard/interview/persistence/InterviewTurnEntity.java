package com.prepguard.interview.persistence;

import com.prepguard.interview.domain.InterviewTypes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "interview_turns")
public class InterviewTurnEntity {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "turn_index", nullable = false)
    private int turnIndex;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private InterviewTypes.TurnRole role;

    @Column(length = 200)
    private String topic;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "code_snippet", columnDefinition = "text")
    private String codeSnippet;

    @Column(name = "is_follow_up", nullable = false)
    private boolean followUp;

    @Column(name = "is_hint", nullable = false)
    private boolean hint;

    @Column(name = "is_skipped", nullable = false)
    private boolean skipped;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InterviewTurnEntity() {}

    public InterviewTurnEntity(
        UUID sessionId, int turnIndex, InterviewTypes.TurnRole role, String topic,
        String content, String codeSnippet, boolean followUp, boolean hint,
        boolean skipped, Long latencyMs
    ) {
        this.id = UUID.randomUUID();
        this.sessionId = sessionId;
        this.turnIndex = turnIndex;
        this.role = role;
        this.topic = topic;
        this.content = content;
        this.codeSnippet = codeSnippet;
        this.followUp = followUp;
        this.hint = hint;
        this.skipped = skipped;
        this.latencyMs = latencyMs;
        this.createdAt = Instant.now();
    }

    public int getTurnIndex() { return turnIndex; }
    public InterviewTypes.TurnRole getRole() { return role; }
    public String getTopic() { return topic; }
    public String getContent() { return content; }
    public String getCodeSnippet() { return codeSnippet; }
    public boolean isFollowUp() { return followUp; }
    public boolean isHint() { return hint; }
    public boolean isSkipped() { return skipped; }
}
