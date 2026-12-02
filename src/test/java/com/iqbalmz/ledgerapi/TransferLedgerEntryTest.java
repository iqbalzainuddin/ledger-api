package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
public class TransferLedgerEntryTest extends LedgerIntegrationTest {
    @Test
    void recordsOneDebitAndOneCreditForTransfer() throws Exception {
        long sourceAcctId = createAccount("acct-transfer-entry-source");
        long destAcctId = createAccount("acct-transfer-entry-dest");
        deposit(sourceAcctId, "deposit-transfer-entry-source", 1000L);

        mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", "transfer-" + sourceAcctId + "-" + destAcctId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAcctId
                    + ",\"toAccountId\":" + destAcctId
                    + ",\"amountMinorUnits\":400}"))
            .andExpect(status().isCreated());

        Long debitCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry where account_id = ? "
                + "and entry_type = 'DEBIT' and amount_minor_units = ?",
            Long.class,
            sourceAcctId,
            400L
        ));
        assertThat(debitCount).isEqualTo(1L);

        Long creditCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry where account_id = ? "
                + "and entry_type = 'CREDIT' and amount_minor_units = ?",
            Long.class,
            destAcctId,
            400L
        ));
        assertThat(creditCount).isEqualTo(1L);

        Long totalTransferEntries = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry where account_id in (?, ?) "
                + "and entry_type in ('DEBIT', 'CREDIT') and amount_minor_units = ?",
            Long.class,
            sourceAcctId,
            destAcctId,
            400L
        ));
        assertThat(totalTransferEntries).isEqualTo(2L);
    }
}
