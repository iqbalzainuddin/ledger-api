package com.iqbalmz.ledgerapi;

import com.iqbalmz.ledgerapi.api.TransferRequest;
import com.iqbalmz.ledgerapi.error.InsufficientFundsException;
import com.iqbalmz.ledgerapi.persistence.AccountRepository;
import com.iqbalmz.ledgerapi.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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
    @Autowired AccountRepository accountRepository;
    @Autowired PlatformTransactionManager platformTransactionManager;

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

    record Attempt(TransferRequest request, String key, boolean succeeded) {}

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(10, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException("barrier wait failed", ex);
        }
    }

    private Attempt attemptWithPinnedRead(long sourceId,
                                          TransferRequest request,
                                          String key,
                                          CyclicBarrier bothReadSource) {
        TransactionTemplate transaction = new TransactionTemplate(platformTransactionManager);
        try {
            transaction.executeWithoutResult(status -> {
                accountRepository.findById(sourceId).orElseThrow();
                await(bothReadSource);
                transferService.post(request, key);
            });
            return new Attempt(request, key, true);
        } catch (OptimisticLockingFailureException ex) {
            return new Attempt(request, key, false);
        }
    }

    @Test
    void concurrentTransfersDoNotLoseAnUpdate() throws Exception {
        long sourceAccountId = createAccount("acct-concurrent-transfer-source");
        long destAccountIdA = createAccount("acct-concurrent-transfer-dest-1");
        long destAccountIdB = createAccount("acct-concurrent-transfer-dest-2");
        deposit(sourceAccountId, "deposit-concurrent-transfer-source", 1000L);

        CyclicBarrier bothReadSource = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<Attempt>> results = new ArrayList<>();

            results.add(pool.submit(() -> attemptWithPinnedRead(
                sourceAccountId,
                new TransferRequest(sourceAccountId, destAccountIdA, 100L),
                "transfer-019-a",
                bothReadSource
            )));
            results.add(pool.submit(() -> attemptWithPinnedRead(
                sourceAccountId,
                new TransferRequest(sourceAccountId, destAccountIdB, 200L),
                "transfer-019-b",
                bothReadSource
            )));

            List<Attempt> attempts = new ArrayList<>();
            for (Future<Attempt> result : results) {
                attempts.add(result.get(30, TimeUnit.SECONDS));
            }

            assertThat(attempts).hasSize(2);
            assertThat(attempts).filteredOn(Attempt::succeeded).hasSize(1);
            Attempt rejected = attempts.stream()
                .filter(attempt -> !attempt.succeeded())
                .findFirst()
                .orElseThrow();

            transferService.post(rejected.request(), rejected.key());

            assertBalance(sourceAccountId, 700L);
            assertBalance(destAccountIdA, 100L);
            assertBalance(destAccountIdB, 200L);

            long debits = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select coalesce(sum(amount_minor_units), 0) from ledger_entry "
                    + "where account_id = ? and entry_type = 'DEBIT'",
                Long.class,
                sourceAccountId
            ));
            assertThat(debits).as("source debits equal both transfers").isEqualTo(300L);

            int transfers = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select count(*) from transfer where from_account_id = ?",
                Integer.class,
                sourceAccountId
            ));
            assertThat(transfers)
                .as("two transfer rows; the rolled-back attempt left none")
                .isEqualTo(2);
        }

    }
}
