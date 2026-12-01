package com.iqbalmz.ledgerapi.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GenerationType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "ledger_entry")
public class LedgerEntry {
    public enum EntryType {
        DEPOSIT,
        DEBIT,
        CREDIT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private long accountId;

    @Column(name = "amount_minor_units", nullable = false, updatable = false)
    private long amountMinorUnits;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, updatable = false, length = 16)
    private EntryType entryType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {
        // Required by JPA
    }

    private LedgerEntry(long accountId, long amountMinorUnits, EntryType entryType, Instant createdAt) {
        this.accountId = accountId;
        this.amountMinorUnits = amountMinorUnits;
        this.entryType = entryType;
        this.createdAt = createdAt;
    }

    public static LedgerEntry deposit(long accountId, long amountMinorUnits, Instant createdAt) {
        return new LedgerEntry(accountId, amountMinorUnits, EntryType.DEPOSIT, createdAt);
    }

    public static LedgerEntry debit(long accountId, long amountMinorUnits, Instant createdAt) {
        return new LedgerEntry(accountId, amountMinorUnits, EntryType.DEBIT, createdAt);
    }

    public static LedgerEntry credit(long accountId, long amountMinorUnits, Instant createdAt) {
        return new LedgerEntry(accountId, amountMinorUnits, EntryType.CREDIT, createdAt);
    }

    public long getId() {
        return id;
    }

    public long getAccountId() {
        return accountId;
    }

    public long getAmountMinorUnits() {
        return amountMinorUnits;
    }

    public EntryType getEntryType() {
        return entryType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
