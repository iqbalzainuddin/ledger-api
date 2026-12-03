package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@Import(TestcontainersConfiguration.class)
public class IdempotencyTest extends LedgerIntegrationTest {
    @Test
    void rejectsDepositWithoutIdempotencyKey() throws Exception {
        long accountId = createAccount("acct-idempotency-deposit");

        MvcResult result = mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY"))
            .andReturn();

        assertBalance(accountId, 0L);

        jsonPath("$.status").value(400).match(result);
        jsonPath("$.type").value("https://example.com/problems/missing-idempotency-key").match(result);
        jsonPath("$.title").value("Missing idempotency key").match(result);
        jsonPath("$.detail").value("The Idempotency-Key header is required.").match(result);
        jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY").match(result);
    }

    @Test
    void rejectsTransferWithoutIdempotencyKey() throws Exception {
        long sourceAccountId = createAccount("transfer-idempotency-source");
        long destAccountId= createAccount("transfer-idempotency-dest");
        deposit(sourceAccountId, "deposit-idempotency-source", 1000L);

        MvcResult result = mockMvc.perform(post("/api/v1/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAccountId
                    + ",\"toAccountId\":" + destAccountId
                    + ",\"amountMinorUnits\":400}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY"))
            .andReturn();

        assertBalance(sourceAccountId, 1000L);
        assertBalance(destAccountId, 0L);

        jsonPath("$.status").value(400).match(result);
        jsonPath("$.type").value("https://example.com/problems/missing-idempotency-key").match(result);
        jsonPath("$.title").value("Missing idempotency key").match(result);
        jsonPath("$.detail").value("The Idempotency-Key header is required.").match(result);
        jsonPath("$.code").value("MISSING_IDEMPOTENCY_KEY").match(result);
    }

    @Test
    void replaysOriginalResponseForSameKeyAndSamePayload() throws Exception {
        long sourceAcctId = createAccount("acct-replay-idempotency-source");
        long destAcctId = createAccount("acct-replay-idempotency-dest");
        deposit(sourceAcctId, "deposit-acct-source", 1000L);

        String body = "{\"fromAccountId\":" + sourceAcctId
            + ",\"toAccountId\":" + destAcctId
            + ",\"amountMinorUnits\":400}";

        MvcResult firstResult = mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", "replay-transfer-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andReturn();

        MvcResult secondResult = mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", "replay-transfer-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andReturn();

        assertThat(secondResult.getResponse().getContentAsString())
            .isEqualTo(firstResult.getResponse().getContentAsString());

        assertBalance(sourceAcctId, 600L);
        assertBalance(destAcctId, 400L);

        Integer transferCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from transfer where from_account_id = ? and to_account_id = ?",
            Integer.class,
            sourceAcctId,
            destAcctId
        ));
        assertThat(transferCount).isEqualTo(1);

        Instant createdAt = jdbcTemplate.queryForObject(
            "select created_at from idempotency_record where idem_key = ?", Instant.class, "replay-transfer-key");
        Instant expiresAt = jdbcTemplate.queryForObject(
            "select expires_at from idempotency_record where idem_key = ?", Instant.class, "replay-transfer-key");

        assertThat(expiresAt).isEqualTo(Objects.requireNonNull(createdAt).plus(Duration.ofHours(24)));
    }

    @Test
    void replaysDepositOriginalResponseForSameKeyAndSamePayload() throws Exception {
        long accountId = createAccount("acct-deposit-replay");

        MvcResult firstResult = mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", "replay-deposit-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isCreated())
            .andReturn();

        MvcResult secondResult = mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", "replay-deposit-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isCreated())
            .andReturn();

        assertThat(secondResult.getResponse().getContentAsString())
            .isEqualTo(firstResult.getResponse().getContentAsString());

        assertBalance(accountId, 1000L);

        Long ledgerEntryCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry where account_id = ? "
                + "and entry_type = 'DEPOSIT' and amount_minor_units = ?",
            Long.class,
            accountId,
            1000L
        ));
        assertThat(ledgerEntryCount).isEqualTo(1L);

        Instant createdAt = jdbcTemplate.queryForObject(
            "select created_at from idempotency_record where idem_key = ?", Instant.class, "replay-deposit-key");
        Instant expiresAt = jdbcTemplate.queryForObject(
            "select expires_at from idempotency_record where idem_key = ?", Instant.class, "replay-deposit-key");

        assertThat(expiresAt).isEqualTo(Objects.requireNonNull(createdAt).plus(Duration.ofHours(24)));
    }

    @Test
    void rejectsSameKeyWithDifferentPayload() throws Exception {
        long sourceAccountId = createAccount("acct-conflict-source");
        long destAccountId = createAccount("acct-conflict-dest");
        deposit(sourceAccountId, "deposit-conflict-source", 1000L);

        String key = "conflict-transfer-" + sourceAccountId + "-" + destAccountId;

        mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAccountId
                    + ",\"toAccountId\":" + destAccountId
                    + ",\"amountMinorUnits\":100}"))
            .andExpect(status().isCreated())
            .andReturn();

        MvcResult conflictResult = mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAccountId
                    + ",\"toAccountId\":" + destAccountId
                    + ",\"amountMinorUnits\":200}"))
            .andExpect(status().isConflict())
            .andReturn();

        assertBalance(sourceAccountId, 900L);
        assertBalance(destAccountId, 100L);

        Integer transferCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from transfer where from_account_id = ? and to_account_id = ? ",
            Integer.class,
            sourceAccountId,
            destAccountId
        ));
        assertThat(transferCount).isEqualTo(1);

        jsonPath("$.type").value("https://example.com/problems/idempotency-conflict").match(conflictResult);
        jsonPath("$.title").value("Idempotency conflict").match(conflictResult);
        jsonPath("$.detail").value("The idempotency key was already used with a different request payload.").match(conflictResult);
        jsonPath("$.code").value("IDEMPOTENCY_CONFLICT").match(conflictResult);
    }

    @Test
    void rejectsSameDepositKeyWithDifferentPayload() throws Exception {
        long accountId = createAccount("acct-conflict-deposit");
        String key = "conflict-deposit-" + accountId;

        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isCreated());

        MvcResult conflictResult = mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":2000}"))
            .andExpect(status().isConflict())
            .andReturn();

        assertBalance(accountId, 1000L);

        jsonPath("$.type").value("https://example.com/problems/idempotency-conflict").match(conflictResult);
        jsonPath("$.title").value("Idempotency conflict").match(conflictResult);
        jsonPath("$.detail").value("The idempotency key was already used with a different request payload.").match(conflictResult);
        jsonPath("$.code").value("IDEMPOTENCY_CONFLICT").match(conflictResult);
    }
}
