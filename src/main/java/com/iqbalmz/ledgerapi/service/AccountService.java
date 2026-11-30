package com.iqbalmz.ledgerapi.service;

import com.iqbalmz.ledgerapi.domain.Account;
import com.iqbalmz.ledgerapi.error.AccountNotFoundException;
import com.iqbalmz.ledgerapi.error.DuplicateAccountException;
import com.iqbalmz.ledgerapi.persistence.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class AccountService {
    private final AccountRepository accountRepository;
    private final Clock clock;

    public AccountService(AccountRepository accountRepository, Clock clock) {
        this.accountRepository = accountRepository;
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
    public void deposit(long accountId, long amountMinorUnits) {
        Account account = accountRepository.findById(accountId)
            .orElseThrow(() -> new AccountNotFoundException(accountId));

        account.deposit(amountMinorUnits);
    }
}
