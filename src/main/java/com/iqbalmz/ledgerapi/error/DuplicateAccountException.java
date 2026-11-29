package com.iqbalmz.ledgerapi.error;

public class DuplicateAccountException extends RuntimeException {
    private final String externalId;

    public DuplicateAccountException(String externalId) {
        super("Account with external id '" + externalId + "' already exists");
        this.externalId = externalId;
    }

    public String getExternalId() {
        return externalId;
    }
}
