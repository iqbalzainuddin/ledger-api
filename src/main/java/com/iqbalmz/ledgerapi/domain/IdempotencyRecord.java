package com.iqbalmz.ledgerapi.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "idempotency_record")
public class IdempotencyRecord {
    public enum Status {
        IN_PROGRESS,
        COMPLETED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "endpoint", nullable = false, updatable = false, length = 64)
    private String endpoint;

    @Column(name = "idem_key", nullable = false, updatable = false)
    private String idemKey;

    @Column(name = "payload_hash", nullable = false, updatable = false, length = 64)
    private String payloadHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private Status status;

    @Column(name = "response_status", updatable = false)
    private int responseStatus;

    @Column(name = "response_snapshot", updatable = false)
    private String responseSnapshot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    protected IdempotencyRecord() {
        // Required by JPA
    }

    private IdempotencyRecord(String endpoint,
                              String idemKey,
                              String payloadHash,
                              Status status,
                              int responseStatus,
                              String responseSnapshot,
                              Instant createdAt,
                              Instant expiresAt) {
        this.endpoint = endpoint;
        this.idemKey = idemKey;
        this.payloadHash = payloadHash;
        this.status = status;
        this.responseStatus = responseStatus;
        this.responseSnapshot = responseSnapshot;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public static IdempotencyRecord completed(String endpoint,
                                              String idemKey,
                                              String payloadHash,
                                              int responseStatus,
                                              String responseSnapshot,
                                              Instant createdAt,
                                              Instant expiresAt) {
        return new IdempotencyRecord(
            endpoint,
            idemKey,
            payloadHash,
            Status.COMPLETED,
            responseStatus,
            responseSnapshot,
            createdAt,
            expiresAt
        );
    }

    public long getId() {
        return id;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getIdemKey() {
        return idemKey;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public Status getStatus() {
        return status;
    }

    public int getResponseStatus() {
        return responseStatus;
    }

    public String getResponseSnapshot() {
        return responseSnapshot;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
