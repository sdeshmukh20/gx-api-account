package com.gx.account.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_records")
public class AuditRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 128)
    private String actor;

    @Column(nullable = false, length = 128)
    private String target;

    @Column(nullable = false, length = 64)
    private String action;

    @Column(nullable = false)
    private String reason;

    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(nullable = false)
    private Instant timestamp;

    protected AuditRecord() {}

    public AuditRecord(String actor, String target, String action, String reason, String requestId) {
        this.actor = actor;
        this.target = target;
        this.action = action;
        this.reason = reason;
        this.requestId = requestId;
        this.timestamp = Instant.now();
    }
}
