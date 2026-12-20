package com.prepguard.interview.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LlmAuditLogRepository extends JpaRepository<LlmAuditLogEntity, UUID> {}
