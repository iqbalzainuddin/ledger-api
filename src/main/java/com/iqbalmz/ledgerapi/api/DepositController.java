package com.iqbalmz.ledgerapi.api;

import com.iqbalmz.ledgerapi.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}/deposits")
public class DepositController {
    private final AccountService accountService;

    public DepositController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<DepositResponse> deposit(
        @PathVariable("accountId") long accountId,
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody DepositRequest request
    ) {
        DepositResponse body = accountService.deposit(accountId, request.amountMinorUnits(), idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
