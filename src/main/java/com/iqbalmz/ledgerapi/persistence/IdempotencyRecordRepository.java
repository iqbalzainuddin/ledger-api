package com.iqbalmz.ledgerapi.persistence;

import com.iqbalmz.ledgerapi.domain.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {
    Optional<IdempotencyRecord> findByEndpointAndIdemKey(String endpoint, String idemKey);
}
