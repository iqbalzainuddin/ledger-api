package com.iqbalmz.ledgerapi.api;

import jakarta.validation.constraints.Positive;

public record DepositRequest(
        @Positive
        long amountMinorUnits) {
}
