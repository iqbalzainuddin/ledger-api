package com.iqbalmz.ledgerapi.domain;

import com.iqbalmz.ledgerapi.error.InsufficientFundsException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "account")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "external_id", nullable = false, unique = true, length = 64)
    private String externalId;

    @Column(name = "balance_minor_units", nullable = false)
    private long balanceMinorUnits;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {
        // Required by JPA
    }

    public Account(String externalId, Instant createdAt) {
        this.externalId = externalId;
        this.balanceMinorUnits = 0L;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public String getExternalId() {
        return externalId;
    }

    public long getBalanceMinorUnits() {
        return balanceMinorUnits;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void deposit(long amountMinorUnits) {
        this.balanceMinorUnits = Math.addExact(this.balanceMinorUnits, amountMinorUnits);
    }

    public void debit(long amountMinorUnits) {
        long updated = Math.subtractExact(balanceMinorUnits, amountMinorUnits);
        if (updated < 0) {
            throw new InsufficientFundsException(
                this.id,
                amountMinorUnits,
                this.balanceMinorUnits
            );
        }
        this.balanceMinorUnits = updated;
    }
}
