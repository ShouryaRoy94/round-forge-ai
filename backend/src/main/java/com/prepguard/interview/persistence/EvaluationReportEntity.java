package com.prepguard.interview.persistence;

import com.prepguard.interview.domain.EvaluationReport;
import com.prepguard.interview.domain.InterviewTypes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "evaluation_reports")
public class EvaluationReportEntity {
    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(name = "overall_score", nullable = false)
    private int overallScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "hire_signal", nullable = false, length = 16)
    private InterviewTypes.HireSignal hireSignal;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dimension_scores", nullable = false, columnDefinition = "jsonb")
    private EvaluationReport.DimensionScores dimensionScores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "question_feedback", nullable = false, columnDefinition = "jsonb")
    private java.util.List<EvaluationReport.QuestionFeedback> questionFeedback;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "study_checklist", nullable = false, columnDefinition = "jsonb")
    private java.util.List<EvaluationReport.StudyItem> studyChecklist;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "recurring_gaps", nullable = false, columnDefinition = "jsonb")
    private java.util.List<String> recurringGaps;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EvaluationReportEntity() {}

    public EvaluationReportEntity(EvaluationReport report) {
        this.id = UUID.randomUUID();
        this.sessionId = report.sessionId();
        this.overallScore = report.overallScore();
        this.hireSignal = report.hireSignal();
        this.dimensionScores = report.dimensionScores();
        this.questionFeedback = report.questionFeedback();
        this.studyChecklist = report.studyChecklist();
        this.recurringGaps = report.recurringGaps();
        this.createdAt = Instant.now();
    }

    public EvaluationReport toReport() {
        return new EvaluationReport(
            sessionId, overallScore, hireSignal, dimensionScores,
            questionFeedback, studyChecklist, recurringGaps
        );
    }

    public void setStudyChecklist(java.util.List<EvaluationReport.StudyItem> checklist) {
        this.studyChecklist = checklist;
    }
}
