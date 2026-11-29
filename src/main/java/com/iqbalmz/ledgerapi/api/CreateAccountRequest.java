package com.iqbalmz.ledgerapi.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
        @NotBlank
        @Size(max = 64)
        String externalId) {
}
