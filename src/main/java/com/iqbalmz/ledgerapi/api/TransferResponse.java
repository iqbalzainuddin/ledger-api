package com.iqbalmz.ledgerapi.api;

import java.time.Instant;

public record TransferResponse(
    long transferId,
    long fromAccountId,
    long toAccountId,
    long amountMinorUnits,
    String status,
    Instant createdAt
) {
}
