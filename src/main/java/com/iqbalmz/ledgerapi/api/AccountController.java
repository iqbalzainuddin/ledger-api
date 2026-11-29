package com.iqbalmz.ledgerapi.api;

import com.iqbalmz.ledgerapi.domain.Account;
import com.iqbalmz.ledgerapi.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {
    private static final String CURRENCY_USD = "USD";

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> create(
            @Valid @RequestBody CreateAccountRequest request
    ) {
        Account account = accountService.create(request.externalId());

        AccountResponse body = new AccountResponse(
            account.getId(),
            account.getExternalId(),
            account.getBalanceMinorUnits(),
            CURRENCY_USD,
            account.getCreatedAt()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getById(@PathVariable("id") long id) {
        Account account = accountService.getById(id);

        AccountResponse body = new AccountResponse(
            account.getId(),
            account.getExternalId(),
            account.getBalanceMinorUnits(),
            CURRENCY_USD,
            account.getCreatedAt()
        );

        return ResponseEntity.ok(body);
    }
}
