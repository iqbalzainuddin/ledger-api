package com.iqbalmz.ledgerapi.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.Objects;

public record TransferRequest(
    @NotNull Long fromAccountId,
    @NotNull Long toAccountId,
    @Positive long amountMinorUnits
) {
    @AssertTrue(message = "fromAccountId and toAccountId must be different")
    @JsonIgnore
    public boolean isAccountDifferent() {
        return !Objects.equals(fromAccountId(), toAccountId());
    }
}
