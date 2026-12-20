package com.prepguard.interview.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "llm_audit_logs")
public class LlmAuditLogEntity {
    @Id
    private UUID id;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "agent_phase", nullable = false, length = 32)
    private String agentPhase;

    @Column(name = "model_name", nullable = false, length = 120)
    private String modelName;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LlmAuditLogEntity() {}

    public static LlmAuditLogEntity completed(
        UUID sessionId, String phase, String modelName, long latencyMs
    ) {
        return new LlmAuditLogEntity(sessionId, phase, modelName, latencyMs, "SUCCESS", null);
    }

    public static LlmAuditLogEntity failed(
        UUID sessionId, String phase, String modelName, long latencyMs, String error
    ) {
        String safeError = error == null ? "LLM request failed" : error;
        if (safeError.length() > 2000) {
            safeError = safeError.substring(0, 2000);
        }
        return new LlmAuditLogEntity(sessionId, phase, modelName, latencyMs, "FAILED", safeError);
    }

    private LlmAuditLogEntity(
        UUID sessionId, String phase, String modelName, long latencyMs,
        String status, String errorMessage
    ) {
        this.id = UUID.randomUUID();
        this.sessionId = sessionId;
        this.agentPhase = phase;
        this.modelName = modelName;
        this.latencyMs = latencyMs;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdAt = Instant.now();
    }
}
