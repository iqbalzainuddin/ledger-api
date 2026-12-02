package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
public class InsufficientFundsTest extends LedgerIntegrationTest {
    @Test
    void rejectsTransferWhenSourceBalanceIsLessThanAmount() throws Exception {
        long sourceAcctId = createAccount("acct-insufficient-source");
        long destAcctId = createAccount("acct-insufficient-dest");
        deposit(sourceAcctId, "deposit-insufficient-source", 500L);

        MvcResult result = mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", "transfer-" + sourceAcctId + "-" + destAcctId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAcctId
                    + ",\"toAccountId\":" + destAcctId
                    + ",\"amountMinorUnits\":600}"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"))
            .andReturn();

        assertBalance(sourceAcctId, 500L);
        assertBalance(destAcctId, 0L);

        Long transferEntryCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry where account_id in (?, ?) "
                + "and entry_type in ('DEBIT', 'CREDIT')",
            Long.class,
            sourceAcctId,
            destAcctId
        ));
        assertThat(transferEntryCount).isZero();

        Long transferCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from transfer where from_account_id = ? and to_account_id = ?",
            Long.class,
            sourceAcctId,
            destAcctId
        ));
        assertThat(transferCount).isZero();

        jsonPath("$.status").value(422).match(result);
        jsonPath("$.type").value("https://example.com/problems/insufficient-funds").match(result);
        jsonPath("$.title").value("Insufficient funds").match(result);
        jsonPath("$.detail")
            .value("The source account does not have enough funds to complete this transfer.")
            .match(result);
    }
}
