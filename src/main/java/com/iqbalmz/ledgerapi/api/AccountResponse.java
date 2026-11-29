package com.iqbalmz.ledgerapi.api;

import java.time.Instant;

public record AccountResponse(
        long id,
        String externalId,
        long balanceMinorUnits,
        String currency,
        Instant createdAt) {
}
