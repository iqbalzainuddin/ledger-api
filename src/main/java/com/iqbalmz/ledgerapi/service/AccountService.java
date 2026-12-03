package com.iqbalmz.ledgerapi.service;

import com.iqbalmz.ledgerapi.api.DepositResponse;
import com.iqbalmz.ledgerapi.domain.Account;
import com.iqbalmz.ledgerapi.domain.LedgerEntry;
import com.iqbalmz.ledgerapi.error.AccountNotFoundException;
import com.iqbalmz.ledgerapi.error.DuplicateAccountException;
import com.iqbalmz.ledgerapi.persistence.AccountRepository;
import com.iqbalmz.ledgerapi.persistence.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class AccountService {
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final Clock clock;
    private final IdempotencyService idempotencyService;
    private final RequestHasher requestHasher;

    public AccountService(AccountRepository accountRepository,
                          LedgerEntryRepository ledgerEntryRepository,
                          Clock clock, IdempotencyService idempotencyService, RequestHasher requestHasher) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.clock = clock;
        this.idempotencyService = idempotencyService;
        this.requestHasher = requestHasher;
    }

    @Transactional
    public Account create(String externalId) {
        if (accountRepository.findByExternalId(externalId).isPresent()) {
            throw new DuplicateAccountException(externalId);
        }

        Account account = new Account(externalId, clock.instant());
        return accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public Account getById(long id) {
        return accountRepository.findById(id)
            .orElseThrow(() -> new AccountNotFoundException(id));
    }

    private DepositResponse postDeposit(long accountId, long amountMinorUnits) {
        Account account = accountRepository.findById(accountId)
            .orElseThrow(() -> new AccountNotFoundException(accountId));

        account.deposit(amountMinorUnits);

        LedgerEntry entry = ledgerEntryRepository.save(
            LedgerEntry.deposit(accountId, amountMinorUnits, clock.instant())
        );

        return new DepositResponse(
            entry.getId(),
            accountId,
            amountMinorUnits,
            account.getBalanceMinorUnits()
        );
    }

    @Transactional
    public DepositResponse deposit(long accountId, long amountMinorUnits, String idempotencyKey) {
        String endpoint = "POST /api/v1/accounts/{accountId}/deposits";
        String hash = requestHasher.sha256(
            "accountId=" + accountId + "|amount=" + amountMinorUnits);

        return idempotencyService.execute(
            endpoint,
            idempotencyKey,
            hash,
            DepositResponse.class,
            () -> postDeposit(accountId, amountMinorUnits)
        );
    }
}
