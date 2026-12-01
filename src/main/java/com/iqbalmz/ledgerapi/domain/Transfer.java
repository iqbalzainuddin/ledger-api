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
@Table(name = "transfer")
public class Transfer {
    public enum Status {
        POSTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "from_account_id", nullable = false, updatable = false)
    private long fromAccountId;

    @Column(name = "to_account_id", nullable = false, updatable = false)
    private long toAccountId;

    @Column(name = "amount_minor_units", nullable = false, updatable = false)
    private long amountMinorUnits;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, updatable = false, length = 16)
    private Status status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Transfer() {
        // Required by JPA
    }

    private Transfer(long fromAccountId,
                    long toAccountId,
                    long amountMinorUnits,
                    Status status,
                    Instant createdAt) {
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amountMinorUnits = amountMinorUnits;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static Transfer posted(long fromAccountId,
                                  long toAccountId,
                                  long amountMinorUnits,
                                  Instant createdAt) {
        return new Transfer(fromAccountId, toAccountId, amountMinorUnits, Status.POSTED, createdAt);
    }

    public long getId() {
        return id;
    }

    public long getFromAccountId() {
        return fromAccountId;
    }

    public long getToAccountId() {
        return toAccountId;
    }

    public long getAmountMinorUnits() {
        return amountMinorUnits;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
