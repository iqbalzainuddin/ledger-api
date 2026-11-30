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

    public AccountService(AccountRepository accountRepository,
                          LedgerEntryRepository ledgerEntryRepository,
                          Clock clock) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.clock = clock;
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

    @Transactional
    public DepositResponse deposit(long accountId, long amountMinorUnits) {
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
}
