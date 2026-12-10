package com.mubashir.springbootlearning.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_events", indexes = @Index(name = "idx_audit_occurred_at", columnList = "occurred_at"))
public class AuditEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 12)
    private String method;
    @Column(nullable = false, length = 512)
    private String path;
    @Column(nullable = false)
    private int statusCode;
    @Column(length = 16)
    private String actorType;
    @Column(length = 100)
    private String actorId;
    @Column(length = 64)
    private String remoteAddress;
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;
    @PrePersist void onCreate() { occurredAt = Instant.now(); }
    public Long getId() { return id; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public int getStatusCode() { return statusCode; }
    public void setStatusCode(int statusCode) { this.statusCode = statusCode; }
    public String getActorType() { return actorType; }
    public void setActorType(String actorType) { this.actorType = actorType; }
    public String getActorId() { return actorId; }
    public void setActorId(String actorId) { this.actorId = actorId; }
    public String getRemoteAddress() { return remoteAddress; }
    public void setRemoteAddress(String remoteAddress) { this.remoteAddress = remoteAddress; }
    public Instant getOccurredAt() { return occurredAt; }
}
