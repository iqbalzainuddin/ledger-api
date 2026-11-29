package com.iqbalmz.ledgerapi.api;

import com.iqbalmz.ledgerapi.domain.Account;
import com.iqbalmz.ledgerapi.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
