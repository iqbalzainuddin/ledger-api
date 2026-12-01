package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class InsufficientFundsTest {
    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbcTemplate;

    private long createAccount(String externalId) throws Exception {
        mockMvc.perform(post("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"externalId\":\"" + externalId + "\"}"))
            .andExpect(status().isCreated());

        return Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select id from account where external_id = ?",
            Long.class,
            externalId
        ));
    }

    private void deposit(long accountId, String idempotencyKey, long amountMinorUnits) throws Exception {
        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":" + amountMinorUnits + "}"))
            .andExpect(status().isCreated());
    }

    private void assertBalance(long accountId, long expected) {
        Long balance = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select balance_minor_units from account where account_id = ?",
            Long.class,
            accountId
        ));
        assertThat(balance).isEqualTo(expected);
    }

    @Test
    void rejectsTransferWhenSourceBalanceIsLessThanAmount() throws Exception {
        long sourceAcctId = createAccount("acct-insufficient-source");
        long destAcctId = createAccount("acct-insufficient-dest");
        deposit(sourceAcctId, "deposit-insufficient-source", 500L);

        mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", "transfer-insufficient-fr-led-012")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAcctId
                    + ",\"toAccountId\":" + destAcctId
                    + ",\"amountMinorUnits\":600}"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUND"));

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
            "select count(*) from transfer where from_account_id = ? and to_account_id",
            Long.class,
            sourceAcctId,
            destAcctId
        ));
        assertThat(transferCount).isZero();
    }
}
