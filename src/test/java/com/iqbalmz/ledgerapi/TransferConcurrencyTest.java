package com.iqbalmz.ledgerapi;

import com.iqbalmz.ledgerapi.api.TransferRequest;
import com.iqbalmz.ledgerapi.error.InsufficientFundsException;
import com.iqbalmz.ledgerapi.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
public class TransferConcurrencyTest extends LedgerIntegrationTest {
    @Autowired TransferService transferService;

    private long balanceOf(long accountId) {
        return Objects.requireNonNull(jdbcTemplate.queryForObject(
            "select balance_minor_units from account where id = ?",
            Long.class,
            accountId
        ));
    }

    @Test
    void concurrentTransfersNeverOutdrawSource() throws Exception {
        long sourceAccountId = createAccount("acct-concurrency-source");
        long destAccountId = createAccount("acct-concurrency-dest");
        deposit(sourceAccountId, "deposit-concurrency-source", 1000L);

        int attempts = 20;
        CyclicBarrier start = new CyclicBarrier(attempts);
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        List<Future<Boolean>> results = new ArrayList<>();

        try {
            for (int i = 0; i < attempts; i++) {
                int index = i;
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        transferService.post(
                            new TransferRequest(sourceAccountId, destAccountId, 100L),
                            "concurrency-transfer-" + index
                        );
                        return true;
                    } catch (InsufficientFundsException | OptimisticLockingFailureException e) {
                        return false;
                    }
                }));
            }

            int succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }

            long sourceBalance = balanceOf(sourceAccountId);
            long destBalance = balanceOf(destAccountId);

            assertThat(succeeded).isPositive();
            assertThat(succeeded).isLessThanOrEqualTo(10);
            assertThat(sourceBalance).isGreaterThanOrEqualTo(0L);
            assertThat(sourceBalance).isEqualTo(1000L - 100L * succeeded);
            assertThat(destBalance).isEqualTo(succeeded * 100L);

            long totalDebits = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select coalesce(sum(amount_minor_units), 0) from ledger_entry "
                    + "where account_id = ? and entry_type = 'DEBIT'",
                Long.class,
                sourceAccountId
            ));
            assertThat(totalDebits).isLessThanOrEqualTo(1000L);
            assertThat(totalDebits).isEqualTo(1000L - sourceBalance);

            Integer transfers = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select count(*) from transfer where from_account_id = ? and to_account_id = ?",
                Integer.class,
                sourceAccountId,
                destAccountId
            ));
            assertThat(transfers).isEqualTo(succeeded);

            System.out.printf(
                "concurrency result: succeeded=%d, sourceBalance=%d, destBalance=%d, totalDebits=%d, transfers=%d%n",
                succeeded, sourceBalance, destBalance, totalDebits, transfers
            );
        } finally {
            pool.shutdownNow();
        }
    }
}
