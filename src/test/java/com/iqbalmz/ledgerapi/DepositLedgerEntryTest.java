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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class DepositLedgerEntryTest {
    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void recordsOneDepositEntry() throws Exception {
        String externalId = "acct-deposit-entry-1";

        mockMvc.perform(post("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"externalId\":\"" + externalId + "\"}"))
            .andExpect(status().isCreated());

        Long accountId = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select id from account where external_id = ?",
            Long.class,
            externalId
        ));

        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isCreated());

        Long count = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select count(*) from ledger_entry "
                + "where account_id = ? and entry_type = 'DEPOSIT' and amount_minor_units = ?",
            Long.class,
            accountId,
            1000L
        ));
        assertThat(count).isEqualTo(1L);
    }
}
