package com.iqbalmz.ledgerapi;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@Import(TestcontainersConfiguration.class)
public class TransferControllerTest extends LedgerIntegrationTest {
    @Test
    void postsAtomicTransferAndUpdatesBothBalances() throws Exception {
        long sourceAccountId = createAccount("acct-transfer-source-1");
        long destAccountId = createAccount("acct-transfer-destination-1");
        deposit(sourceAccountId, "deposit-source-fr-led-011", 1000L);

        MvcResult result = mockMvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", "transfer-fr-led-011")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fromAccountId\":" + sourceAccountId
                    + ",\"toAccountId\":" + destAccountId
                    + ",\"amountMinorUnits\":400}"))
            .andExpect(status().isCreated())
            .andReturn();

        assertBalance(sourceAccountId, 600L);
        assertBalance(destAccountId, 400L);

        Long entryCount = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry where account_id in (?, ?) "
                + "and entry_type in ('DEBIT', 'CREDIT')",
            Long.class,
            sourceAccountId,
            destAccountId
        ));
        assertThat(entryCount).isEqualTo(2L);

        jsonPath("$.transferId").isNumber().match(result);
        jsonPath("$.fromAccountId").value(Math.toIntExact(sourceAccountId)).match(result);
        jsonPath("$.toAccountId").value(Math.toIntExact(destAccountId)).match(result);
        jsonPath("$.amountMinorUnits").value(400).match(result);
        jsonPath("$.status").value("POSTED").match(result);
        jsonPath("$.createdAt").isNotEmpty().match(result);
    }
}
