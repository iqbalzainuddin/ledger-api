package com.iqbalmz.ledgerapi.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferRequest(
    @NotNull Long fromAccountId,
    @NotNull Long toAccountId,
    @Positive long amountMinorUnits
) {
}
