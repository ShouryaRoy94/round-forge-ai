package com.prepguard.interview.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationReportRepository extends JpaRepository<EvaluationReportEntity, UUID> {
    Optional<EvaluationReportEntity> findBySessionId(UUID sessionId);
}
