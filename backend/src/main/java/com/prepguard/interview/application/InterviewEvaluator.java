package com.prepguard.interview.application;

import com.prepguard.interview.agent.EvaluationAgentService;
import com.prepguard.interview.domain.InterviewTypes;
import com.prepguard.interview.persistence.InterviewSessionRepository;
import com.prepguard.interview.persistence.InterviewTurnRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class InterviewEvaluator {
    private static final Logger logger = LoggerFactory.getLogger(InterviewEvaluator.class);

    private final InterviewSessionRepository sessions;
    private final InterviewTurnRepository turns;
    private final EvaluationAgentService agent;
    private final EvaluationPersistenceService persistence;

    public InterviewEvaluator(
        InterviewSessionRepository sessions,
        InterviewTurnRepository turns,
        EvaluationAgentService agent,
        EvaluationPersistenceService persistence
    ) {
        this.sessions = sessions;
        this.turns = turns;
        this.agent = agent;
        this.persistence = persistence;
    }

    @Async
    public void evaluate(UUID sessionId, UUID userId) {
        var session = sessions.findByIdAndUserId(sessionId, userId).orElse(null);
        if (session == null || session.getStatus() != InterviewTypes.Status.EVALUATING) {
            return;
        }
        try {
            var report = agent.evaluate(
                session, turns.findBySessionIdOrderByTurnIndexAsc(sessionId)
            );
            persistence.complete(sessionId, userId, report);
        } catch (RuntimeException exception) {
            logger.error("Interview evaluation failed for session {}", sessionId, exception);
            persistence.fail(sessionId, userId);
        }
    }
}
