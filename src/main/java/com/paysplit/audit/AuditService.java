package com.paysplit.audit;

import com.paysplit.security.ClientIp;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Who did what, when, from where, for sensitive actions (logins, rule changes, KYC, disbursements).
 * Details never contain secrets or full identifiers.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(Long actorUserId, String action, String targetType, Object targetId, String details) {
        repository.save(new AuditLog(actorUserId, action, targetType, targetId == null ? null : targetId.toString(),
                ClientIp.current(), details, Instant.now(clock)));
    }

    /** For failures (e.g. failed logins) that must be kept even when the surrounding transaction rolls back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependently(Long actorUserId, String action, String targetType, Object targetId, String details) {
        record(actorUserId, action, targetType, targetId, details);
    }
}
