package com.iqbalmz.ledgerapi.error;

public class InsufficientFundsException extends RuntimeException {
    private final long accountId;
    private final long requestedMinorUnits;
    private final long availableMinorUnits;

    public InsufficientFundsException(long accountId,
                                      long requestedMinorUnits,
                                      long availableMinorUnits) {
        super("The source account does not have enough funds to complete this transfer.");
        this.accountId = accountId;
        this.requestedMinorUnits = requestedMinorUnits;
        this.availableMinorUnits = availableMinorUnits;
    }

    public long getAccountId() {
        return accountId;
    }

    public long getRequestedMinorUnits() {
        return requestedMinorUnits;
    }

    public long getAvailableMinorUnits() {
        return availableMinorUnits;
    }
}
