package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
public class DepositControllerTest extends LedgerIntegrationTest {
    @Test
    void acceptsPositiveDepositAndIncreaseBalance() throws Exception {
        long id = createAccount("acct-deposit-1");

        mockMvc.perform(post("/api/v1/accounts/{id}/deposits", id)
                .header("Idempotency-Key", "deposit-" + id + "-1000")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/accounts/{id}/deposits", id)
                    .header("Idempotency-Key", "deposit-" + id + "-500")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"amountMinorUnits\":500}"))
            .andExpect(status().isCreated());

        Long balance = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select balance_minor_units from account where id = ?",
            Long.class,
            id
        ));
        assertThat(balance).isEqualTo(1500L);
    }

    @Test
    void rejectsZeroDeposit() throws Exception {
        long accountId = createAccount("acct-deposit-zero");

        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", "deposit-" + accountId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":0}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertBalance(accountId, 0L);
    }

    @Test
    void rejectsNegativeDeposit() throws Exception {
        long accountId = createAccount("acct-deposit-negative");

        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", "deposit-" + accountId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":-1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertBalance(accountId, 0L);
    }
}
