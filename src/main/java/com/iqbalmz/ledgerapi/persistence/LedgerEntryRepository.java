package com.iqbalmz.ledgerapi.persistence;

import com.iqbalmz.ledgerapi.domain.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
}
