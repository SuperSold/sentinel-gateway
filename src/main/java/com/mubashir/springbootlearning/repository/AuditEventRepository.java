package com.mubashir.springbootlearning.repository;
import com.mubashir.springbootlearning.entity.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.time.Instant;
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findTop100ByOrderByOccurredAtDesc();
    long deleteByOccurredAtBefore(Instant cutoff);
}
