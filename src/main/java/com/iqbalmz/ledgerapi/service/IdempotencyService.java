package com.iqbalmz.ledgerapi.service;

import com.iqbalmz.ledgerapi.domain.IdempotencyRecord;
import com.iqbalmz.ledgerapi.error.IdempotencyConflictException;
import com.iqbalmz.ledgerapi.persistence.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Supplier;

@Service
public class IdempotencyService {
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public IdempotencyService(IdempotencyRecordRepository idempotencyRecordRepository, JsonMapper jsonMapper, Clock clock) {
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    public <T> T execute(String endpoint,
                         String key,
                         String payloadHash,
                         Class<T> responseType,
                         Supplier<T> operation) {
        Optional<IdempotencyRecord> existingRecord =
            idempotencyRecordRepository.findByEndpointAndIdemKey(endpoint, key);

        if (existingRecord.isPresent()) {
            IdempotencyRecord record = existingRecord.get();

            if (!record.getPayloadHash().equals(payloadHash)) {
                throw new IdempotencyConflictException();
            }

            return jsonMapper.readValue(record.getResponseSnapshot(), responseType);
        }

        T response = operation.get();
        Instant now = clock.instant();
        idempotencyRecordRepository.save(IdempotencyRecord.completed(
            endpoint,
            key,
            payloadHash,
            201,
            jsonMapper.writeValueAsString(response),
            now,
            now.plus(Duration.ofHours(24))
        ));

        return response;
    }
}
