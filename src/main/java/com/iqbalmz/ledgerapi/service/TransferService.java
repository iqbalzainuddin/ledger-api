package com.iqbalmz.ledgerapi.service;

import com.iqbalmz.ledgerapi.api.TransferRequest;
import com.iqbalmz.ledgerapi.api.TransferResponse;
import com.iqbalmz.ledgerapi.domain.Account;
import com.iqbalmz.ledgerapi.domain.LedgerEntry;
import com.iqbalmz.ledgerapi.domain.Transfer;
import com.iqbalmz.ledgerapi.error.AccountNotFoundException;
import com.iqbalmz.ledgerapi.persistence.AccountRepository;
import com.iqbalmz.ledgerapi.persistence.LedgerEntryRepository;
import com.iqbalmz.ledgerapi.persistence.TransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class TransferService {
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransferRepository transferRepository;
    private final Clock clock;
    private final RequestHasher requestHasher;
    private final IdempotencyService idempotencyService;

    public TransferService(AccountRepository accountRepository,
                           LedgerEntryRepository ledgerEntryRepository,
                           TransferRepository transferRepository,
                           Clock clock, RequestHasher requestHasher, IdempotencyService idempotencyService) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.transferRepository = transferRepository;
        this.clock = clock;
        this.requestHasher = requestHasher;
        this.idempotencyService = idempotencyService;
    }

    private TransferResponse postTransfer(TransferRequest request) {
        Account source = accountRepository.findById(request.fromAccountId())
            .orElseThrow(() -> new AccountNotFoundException(request.fromAccountId()));

        Account destination = accountRepository.findById(request.toAccountId())
            .orElseThrow(() -> new AccountNotFoundException(request.toAccountId()));

        source.debit(request.amountMinorUnits());
        destination.deposit(request.amountMinorUnits());

        Instant now = clock.instant();

        ledgerEntryRepository.save(
            LedgerEntry.debit(source.getId(), request.amountMinorUnits(), now)
        );
        ledgerEntryRepository.save(
            LedgerEntry.credit(destination.getId(), request.amountMinorUnits(), now)
        );

        Transfer transfer = transferRepository.save(
            Transfer.posted(
                source.getId(),
                destination.getId(),
                request.amountMinorUnits(),
                now
            )
        );

        return new TransferResponse(
            transfer.getId(),
            transfer.getFromAccountId(),
            transfer.getToAccountId(),
            transfer.getAmountMinorUnits(),
            transfer.getStatus().name(),
            transfer.getCreatedAt()
        );
    }

    @Transactional
    public TransferResponse post(TransferRequest request, String idempotencyKey) {
        String endpoint = "POST /api/v1/transfers";
        String hash = requestHasher.sha256(
            "from=" + request.fromAccountId()
            + "|to=" + request.toAccountId()
            + "|amount=" + request.amountMinorUnits()
        );

        return idempotencyService.execute(
            endpoint,
            idempotencyKey,
            hash,
            TransferResponse.class,
            () -> postTransfer(request)
        );
    }
}
