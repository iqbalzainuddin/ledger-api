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
public class DepositControllerTest {
    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbcTemplate;

    private long createAccount(String externalId) throws Exception {
        mockMvc.perform(post("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"externalId\": \"" + externalId + "\"}"))
            .andExpect(status().isCreated());

        return Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select id from account where external_id = ?",
                Long.class,
                externalId
        ));
    }

    private void assertBalance(long accountId, long expected) {
        Long balance = Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select balance_minor_units from account where id = ?",
            Long.class,
            accountId
        ));
        assertThat(balance).isEqualTo(expected);
    }

    @Test
    void acceptsPositiveDepositAndIncreaseBalance() throws Exception {
        long id = createAccount("acct-deposit-1");

        mockMvc.perform(post("/api/v1/accounts/{id}/deposits", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":1000}"))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/accounts/{id}/deposits", id)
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
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountMinorUnits\":-1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertBalance(accountId, 0L);
    }
}
