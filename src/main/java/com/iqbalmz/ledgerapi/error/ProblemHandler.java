package com.iqbalmz.ledgerapi.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

@RestControllerAdvice
public class ProblemHandler {
    @ExceptionHandler(DuplicateAccountException.class)
    ProblemDetail handleDuplicate(DuplicateAccountException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setType(URI.create("https://example.com/problems/duplicate-account"));
        problem.setTitle("Duplicate external id");
        problem.setDetail("An account with externalId '" + ex.getExternalId() + "' already exists.");
        problem.setProperty("code", "DUPLICATE_ACCOUNT");
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(URI.create("https://example.com/problems/invalid-request"));
        problem.setTitle("Invalid request");
        problem.setDetail("Request validation failed.");
        problem.setProperty("code", "INVALID_REQUEST");
        return problem;
    }

    @ExceptionHandler(AccountNotFoundException.class)
    ProblemDetail handleAccountNotFound(AccountNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setType(URI.create("https://example.com/problems/account-not-found"));
        problem.setTitle("Account not found");
        problem.setDetail("No account exists with id '" + ex.getAccountId() + "'.");
        problem.setProperty("code", "ACCOUNT_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ProblemDetail handleInsufficientFunds(InsufficientFundsException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        problem.setType(URI.create("https://example.com/problems/insufficient-funds"));
        problem.setTitle("Insufficient funds");
        problem.setDetail(ex.getMessage());
        problem.setProperty("code", "INSUFFICIENT_FUNDS");
        return problem;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ProblemDetail handleMissingHeader(MissingRequestHeaderException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(URI.create("https://example.com/problems/missing-idempotency-key"));
        problem.setTitle("Missing idempotency key");
        problem.setDetail("The Idempotency-Key header is required.");
        problem.setProperty("code", "MISSING_IDEMPOTENCY_KEY");
        return problem;
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    ProblemDetail handleIdempotencyConflict(IdempotencyConflictException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setType(URI.create("https://example.com/problems/idempotency-conflict"));
        problem.setTitle("Idempotency conflict");
        problem.setDetail(ex.getMessage());
        problem.setProperty("code", "IDEMPOTENCY_CONFLICT");
        return problem;
    }
}
