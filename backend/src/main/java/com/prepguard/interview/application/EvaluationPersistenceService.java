package com.prepguard.interview.application;

import com.prepguard.interview.domain.EvaluationReport;
import com.prepguard.interview.domain.InterviewTypes;
import com.prepguard.interview.persistence.EvaluationReportEntity;
import com.prepguard.interview.persistence.EvaluationReportRepository;
import com.prepguard.interview.persistence.InterviewSessionRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluationPersistenceService {
    private final InterviewSessionRepository sessions;
    private final EvaluationReportRepository reports;

    public EvaluationPersistenceService(
        InterviewSessionRepository sessions,
        EvaluationReportRepository reports
    ) {
        this.sessions = sessions;
        this.reports = reports;
    }

    @Transactional
    public void complete(UUID sessionId, UUID userId, EvaluationReport report) {
        var session = sessions.findByIdAndUserId(sessionId, userId)
            .orElseThrow(InterviewNotFoundException::new);
        if (session.getStatus() != InterviewTypes.Status.EVALUATING) {
            throw new IllegalStateException("Interview is no longer awaiting evaluation");
        }
        reports.save(new EvaluationReportEntity(report));
        session.setStatus(InterviewTypes.Status.COMPLETED);
        sessions.save(session);
    }

    @Transactional
    public void fail(UUID sessionId, UUID userId) {
        sessions.findByIdAndUserId(sessionId, userId).ifPresent(session -> {
            session.setStatus(InterviewTypes.Status.FAILED);
            sessions.save(session);
        });
    }
}
