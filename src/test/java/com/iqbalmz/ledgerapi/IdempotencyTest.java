package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@Import(TestcontainersConfiguration.class)
public class IdempotencyTest extends LedgerIntegrationTest {
    @Test
    void rejectsDepositWithoutIdempotencyKey() throws Exception {
        long accountId = createAccount("acct-idempotency-deposit");

        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY"));

        assertBalance(accountId, 0L);
    }

    @Test
    void rejectsTransferWithoutIdempotencyKey() throws Exception {
        long sourceAccountId = createAccount("transfer-idempotency-source");
        long destAccountId= createAccount("transfer-idempotency-dest");
        deposit(sourceAccountId, "deposit-idempotency-source", 1000L);

        mockMvc.perform(post("/api/v1/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAccountId
                    + ",\"toAccountId\":" + destAccountId
                    + ",\"amountMinorUnits\":400}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY"));

        assertBalance(sourceAccountId, 1000L);
        assertBalance(destAccountId, 0L);
    }
}
