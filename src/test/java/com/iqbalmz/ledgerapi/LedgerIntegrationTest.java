package com.iqbalmz.ledgerapi;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
abstract class LedgerIntegrationTest {
    @Autowired protected MockMvc mockMvc;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected long createAccount(String externalId) throws Exception {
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

    protected void deposit(long accountId, String idempotencyKey, long amountMinorUnits) throws Exception {
        mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":" + amountMinorUnits + "}"))
            .andExpect(status().isCreated());
    }

    protected void assertBalance(long accountId, long expected) {
        Long balance = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select balance_minor_units from account where id = ?",
            Long.class,
            accountId
        ));
        assertThat(balance).isEqualTo(expected);
    }
}
