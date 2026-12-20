package com.prepguard.interview.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewSessionRepository extends JpaRepository<InterviewSessionEntity, UUID> {
    Optional<InterviewSessionEntity> findByIdAndUserId(UUID id, UUID userId);
    List<InterviewSessionEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
