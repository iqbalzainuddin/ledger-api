package com.iqbalmz.ledgerapi.api;

public record DepositResponse(
    long depositEntryId,
    long accountId,
    long amountMinorUnits,
    long balanceMinorUnits
) {
}
