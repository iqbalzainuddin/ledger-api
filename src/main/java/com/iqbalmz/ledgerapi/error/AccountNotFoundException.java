package com.iqbalmz.ledgerapi.error;

public class AccountNotFoundException extends RuntimeException {
    private final long accountId;

    public AccountNotFoundException(long accountId) {
        super("Account with id '" + accountId + "' was not found");
        this.accountId = accountId;
    }

    public long getAccountId() {
        return accountId;
    }
}
