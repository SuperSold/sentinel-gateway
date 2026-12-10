package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.entity.AuditEvent;
import com.mubashir.springbootlearning.repository.AuditEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;

@Service
public class AuditLogService {
    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);
    private final AuditEventRepository repository;
    private final int retentionDays;
    public AuditLogService(AuditEventRepository repository, @Value("${audit.retention-days:90}") int retentionDays) {
        if (retentionDays < 1 || retentionDays > 3650) throw new IllegalArgumentException("Audit retention must be between 1 and 3650 days");
        this.repository = repository;
        this.retentionDays = retentionDays;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String method, String path, int status, String actorType, String actorId, String remoteAddress) {
        try {
            AuditEvent event = new AuditEvent();
            event.setMethod(method);
            event.setPath(path.length() > 512 ? path.substring(0, 512) : path);
            event.setStatusCode(status);
            event.setActorType(actorType);
            event.setActorId(actorId == null ? null : actorId.substring(0, Math.min(100, actorId.length())));
            event.setRemoteAddress(remoteAddress == null ? null : remoteAddress.substring(0, Math.min(64, remoteAddress.length())));
            repository.save(event);
        } catch (RuntimeException exception) {
            log.warn("Could not persist request audit event");
        }
    }

    @Transactional(readOnly = true)
    public List<AuditSummary> recent() {
        return repository.findTop100ByOrderByOccurredAtDesc().stream()
                .map(e -> new AuditSummary(e.getOccurredAt(), e.getMethod(), e.getPath(), e.getStatusCode(), e.getActorType(), e.getActorId(), e.getRemoteAddress())).toList();
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purgeExpiredEvents() {
        repository.deleteByOccurredAtBefore(Instant.now().minus(retentionDays, ChronoUnit.DAYS));
    }

    public record AuditSummary(java.time.Instant occurredAt, String method, String path, int statusCode, String actorType, String actorId, String remoteAddress) {}
}
