package com.iqbalmz.ledgerapi.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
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
}
