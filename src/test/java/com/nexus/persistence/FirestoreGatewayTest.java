package com.nexus.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.api.core.ApiFuture;
import com.google.api.core.ApiFutures;
import com.google.api.core.SettableApiFuture;

/**
 * Tests for Tactic 1 (ADR-003): timeout + one retry for every Firestore call.
 *
 * No real database is used. Each test hands the gateway a fake request that either
 * answers, never answers (simulates a dropped network), or fails.
 */
@DisplayName("FirestoreGateway: timeout + one retry (ADR-003)")
class FirestoreGatewayTest {

    // Short timings keep most tests fast; the scenario test below uses the real settings.
    private static final long FAST_TIMEOUT_MS = 100;
    private static final long FAST_RETRY_DELAY_MS = 50;

    private static FirestoreGateway fastGateway() {
        return new FirestoreGateway(() -> null, FAST_TIMEOUT_MS, FAST_RETRY_DELAY_MS);
    }

    /** A request that never gets an answer, like Firestore during a network drop. */
    private static <T> ApiFuture<T> neverAnswers() {
        return SettableApiFuture.create();
    }

    @Test
    @DisplayName("Answer on the first try: one attempt, value returned")
    void answersFirstTime() {
        AtomicInteger attempts = new AtomicInteger();

        String result = fastGateway().call("read", db -> {
            attempts.incrementAndGet();
            return ApiFutures.immediateFuture("data");
        });

        assertEquals("data", result);
        assertEquals(1, attempts.get());
    }

    @Test
    @DisplayName("Availability scenario: Firestore never answers -> 2 attempts, error in under 3 s")
    void neverAnswers_failsWithinThreeSeconds() {
        FirestoreGateway gateway = new FirestoreGateway(() -> null,
                FirestoreGateway.DEFAULT_TIMEOUT_MS, FirestoreGateway.DEFAULT_RETRY_DELAY_MS);
        AtomicInteger attempts = new AtomicInteger();

        long start = System.currentTimeMillis();
        DataStoreUnavailableException error = assertThrows(DataStoreUnavailableException.class,
                () -> gateway.call("list inventory", db -> {
                    attempts.incrementAndGet();
                    return neverAnswers();
                }));
        long elapsed = System.currentTimeMillis() - start;

        assertEquals(2, attempts.get(), "one try + exactly one retry");
        assertTrue(elapsed >= 1400, "should wait 1 s + 0.5 s + retry, took " + elapsed + " ms");
        assertTrue(elapsed < 3000, "M1 scenario: problem noticed within 3 s, took " + elapsed + " ms");
        assertTrue(error.getMessage().startsWith(DataStoreUnavailableException.CODE));
        assertEquals("list inventory", error.getOperation());
        System.out.println("[ADR-003 evidence] Firestore not answering -> DATA_STORE_UNAVAILABLE after "
                + elapsed + " ms (limit 3000 ms, before the tactic: ~30000 ms)");
    }

    @Test
    @DisplayName("No answer the first time, answer on the retry -> success")
    void timeoutThenAnswer() {
        AtomicInteger attempts = new AtomicInteger();

        String result = fastGateway().call("read", db ->
                attempts.incrementAndGet() == 1 ? neverAnswers() : ApiFutures.immediateFuture("data"));

        assertEquals("data", result);
        assertEquals(2, attempts.get());
    }

    @Test
    @DisplayName("Connection error the first time, answer on the retry -> success")
    void connectionErrorThenAnswer() {
        AtomicInteger attempts = new AtomicInteger();

        String result = fastGateway().call("read", db ->
                attempts.incrementAndGet() == 1
                        ? ApiFutures.immediateFailedFuture(new RuntimeException("UNAVAILABLE: network down"))
                        : ApiFutures.immediateFuture("data"));

        assertEquals("data", result);
        assertEquals(2, attempts.get());
    }

    @Test
    @DisplayName("Connection error twice -> DataStoreUnavailableException")
    void connectionErrorTwice() {
        AtomicInteger attempts = new AtomicInteger();

        assertThrows(DataStoreUnavailableException.class, () -> fastGateway().call("write", db -> {
            attempts.incrementAndGet();
            return ApiFutures.immediateFailedFuture(new RuntimeException("UNAVAILABLE"));
        }));
        assertEquals(2, attempts.get());
    }

    @Test
    @DisplayName("Business rule error (e.g. negative stock) is not retried and is passed on")
    void businessRuleNotRetried() {
        AtomicInteger attempts = new AtomicInteger();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> fastGateway().call("update stock", db -> {
                    attempts.incrementAndGet();
                    return ApiFutures.immediateFailedFuture(
                            new IllegalStateException("Stock cannot become negative"));
                }));

        assertEquals(1, attempts.get());
        assertEquals("Stock cannot become negative", error.getMessage());
    }

    @Test
    @DisplayName("Database not set up (no key): fails at once, no retry, no request")
    void databaseNotInitialised() {
        AtomicInteger attempts = new AtomicInteger();
        FirestoreGateway gateway = new FirestoreGateway(() -> {
            throw new DataStoreUnavailableException("Firestore is not initialised");
        }, FAST_TIMEOUT_MS, FAST_RETRY_DELAY_MS);

        long start = System.currentTimeMillis();
        assertThrows(DataStoreUnavailableException.class, () -> gateway.call("read", db -> {
            attempts.incrementAndGet();
            return ApiFutures.immediateFuture("data");
        }));

        assertEquals(0, attempts.get());
        assertTrue(System.currentTimeMillis() - start < FAST_RETRY_DELAY_MS);
    }

    @Test
    @DisplayName("A request that timed out is cancelled")
    void timedOutRequestIsCancelled() {
        List<SettableApiFuture<String>> requests = new ArrayList<>();

        assertThrows(DataStoreUnavailableException.class, () -> fastGateway().call("read", db -> {
            SettableApiFuture<String> f = SettableApiFuture.create();
            requests.add(f);
            return f;
        }));

        assertEquals(2, requests.size());
        assertTrue(requests.get(0).isCancelled());
        assertTrue(requests.get(1).isCancelled());
    }

    @Test
    @DisplayName("Default settings: worst case (timeout + delay + timeout) fits the 3 s limit")
    void defaultSettingsFitScenario() {
        long worstCase = FirestoreGateway.MAX_ATTEMPTS * FirestoreGateway.DEFAULT_TIMEOUT_MS
                + FirestoreGateway.DEFAULT_RETRY_DELAY_MS;
        assertEquals(1000, FirestoreGateway.DEFAULT_TIMEOUT_MS);
        assertEquals(500, FirestoreGateway.DEFAULT_RETRY_DELAY_MS);
        assertEquals(2, FirestoreGateway.MAX_ATTEMPTS);
        assertTrue(worstCase < 3000, "worst case " + worstCase + " ms");
    }

    @Test
    @DisplayName("Transaction: ONE attempt with its own (longer) limit, no retry")
    void transactionSingleAttempt() {
        FirestoreGateway gateway = new FirestoreGateway(() -> null, FAST_TIMEOUT_MS, FAST_RETRY_DELAY_MS, 300);
        AtomicInteger attempts = new AtomicInteger();

        long start = System.currentTimeMillis();
        assertThrows(DataStoreUnavailableException.class, () -> gateway.callTransaction("update stock", db -> {
            attempts.incrementAndGet();
            return neverAnswers();
        }));
        long elapsed = System.currentTimeMillis() - start;

        assertEquals(1, attempts.get(), "a transaction is not retried by the gateway");
        assertTrue(elapsed >= 300, "waits the transaction limit, took " + elapsed + " ms");
        assertTrue(elapsed < 300 + FAST_RETRY_DELAY_MS + FAST_TIMEOUT_MS, "no second attempt, took " + elapsed + " ms");
    }

    @Test
    @DisplayName("Transaction that needs more than 1 s (but less than its limit) succeeds")
    void slowTransactionSucceeds() {
        FirestoreGateway gateway = new FirestoreGateway(() -> null, FAST_TIMEOUT_MS, FAST_RETRY_DELAY_MS, 1000);
        SettableApiFuture<Integer> commit = SettableApiFuture.create();
        new Thread(() -> {
            try {
                Thread.sleep(400); // slower than the 100 ms read limit used here
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            commit.set(20);
        }).start();

        Integer saved = gateway.callTransaction("update stock", db -> commit);
        assertEquals(20, saved.intValue());
    }

    @Test
    @DisplayName("Default transaction limit (2.5 s) also fits the 3 s scenario")
    void transactionDefaultFitsScenario() {
        assertEquals(2500, FirestoreGateway.DEFAULT_TRANSACTION_TIMEOUT_MS);
        assertTrue(FirestoreGateway.DEFAULT_TRANSACTION_TIMEOUT_MS < 3000);
    }
}
