package com.nexus.persistence;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.nexus.services.FirebaseService;

/**
 * Persistence layer: the single entry point for Firestore calls (ADR-003, Tactic 1).
 *
 * Every call:
 *   1. waits at most {@code timeoutMs} (default 1 s) for Firestore to answer,
 *   2. if there is no answer (or a connection error), waits {@code retryDelayMs} (default 0.5 s)
 *      and tries exactly once more,
 *   3. if it still fails, logs DATA_STORE_UNAVAILABLE and throws {@link DataStoreUnavailableException}
 *      (turned into HTTP 503 by the API error handler).
 * Worst case: about 1 + 0.5 + 1 = 2.5 s, inside the 3 s limit of the Availability scenario.
 *
 * Business-rule errors (IllegalArgumentException / IllegalStateException, e.g. "stock cannot be
 * negative") are not retried; they are passed straight to the caller.
 *
 * Settings can be tuned without code changes (for the load test):
 *   FIRESTORE_TIMEOUT_MS, FIRESTORE_RETRY_DELAY_MS
 */
public class FirestoreGateway {

    private static final Logger LOGGER = Logger.getLogger(FirestoreGateway.class.getName());

    public static final long DEFAULT_TIMEOUT_MS = 1000;
    public static final long DEFAULT_RETRY_DELAY_MS = 500;
    public static final int MAX_ATTEMPTS = 2;

    private static volatile FirestoreGateway instance;

    private final Supplier<Firestore> dbSource;
    private final long timeoutMs;
    private final long retryDelayMs;

    /** Used by tests: pass a fake database source and short or real timings. */
    public FirestoreGateway(Supplier<Firestore> dbSource, long timeoutMs, long retryDelayMs) {
        this.dbSource = dbSource;
        this.timeoutMs = timeoutMs;
        this.retryDelayMs = retryDelayMs;
    }

    public static FirestoreGateway getInstance() {
        if (instance == null) {
            synchronized (FirestoreGateway.class) {
                if (instance == null) {
                    instance = new FirestoreGateway(
                            FirestoreGateway::realDatabase,
                            readSetting("FIRESTORE_TIMEOUT_MS", DEFAULT_TIMEOUT_MS),
                            readSetting("FIRESTORE_RETRY_DELAY_MS", DEFAULT_RETRY_DELAY_MS));
                }
            }
        }
        return instance;
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    public long getRetryDelayMs() {
        return retryDelayMs;
    }

    /**
     * Runs one Firestore request with timeout + one retry.
     *
     * @param operation short name used in logs, e.g. "list inventory"
     * @param request   builds the request from the database, e.g. {@code db -> db.collection("x").get()}
     */
    public <T> T call(String operation, Function<Firestore, ApiFuture<T>> request) {
        long start = System.nanoTime();
        Throwable lastError = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            ApiFuture<T> future = null;
            try {
                Firestore db = dbSource.get();
                future = request.apply(db);
                T result = future.get(timeoutMs, TimeUnit.MILLISECONDS);
                if (attempt > 1) {
                    LOGGER.info(() -> "Firestore '" + operation + "' succeeded on retry after "
                            + elapsedMs(start) + " ms");
                }
                return result;
            } catch (DataStoreUnavailableException e) {
                throw e; // database not set up: retrying will not help
            } catch (TimeoutException e) {
                cancelQuietly(future);
                lastError = e;
                final int n = attempt;
                LOGGER.warning(() -> "Firestore '" + operation + "' attempt " + n + "/" + MAX_ATTEMPTS
                        + ": no answer within " + timeoutMs + " ms");
            } catch (ExecutionException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                if (isBusinessRuleError(cause)) {
                    throw (RuntimeException) cause;
                }
                lastError = cause;
                final int n = attempt;
                LOGGER.warning(() -> "Firestore '" + operation + "' attempt " + n + "/" + MAX_ATTEMPTS
                        + " failed: " + cause);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                cancelQuietly(future);
                throw new DataStoreUnavailableException(operation, elapsedMs(start), e);
            } catch (RuntimeException e) {
                if (isBusinessRuleError(e)) {
                    throw e;
                }
                lastError = e;
                final int n = attempt;
                LOGGER.warning(() -> "Firestore '" + operation + "' attempt " + n + "/" + MAX_ATTEMPTS
                        + " failed: " + e);
            }

            if (attempt < MAX_ATTEMPTS) {
                sleep(retryDelayMs);
            }
        }

        DataStoreUnavailableException failure =
                new DataStoreUnavailableException(operation, elapsedMs(start), lastError);
        LOGGER.log(Level.SEVERE, failure.getMessage());
        throw failure;
    }

    /**
     * Changes a product's stock inside a Firestore transaction (ADR-003: stock is never wrong or negative).
     * The new quantity is calculated from the value read inside the transaction.
     *
     * @return the saved quantity
     * @throws IllegalArgumentException if the product does not exist
     * @throws IllegalStateException    if the new quantity would be negative (nothing is saved)
     */
    public int updateQuantityInTransaction(String productId, IntUnaryOperator newQuantity) {
        return call("update stock " + productId, db -> db.runTransaction(tx -> {
            DocumentReference ref = db.collection("inventory").document(productId);
            DocumentSnapshot snapshot = tx.get(ref).get();
            if (!snapshot.exists()) {
                throw new IllegalArgumentException("Product " + productId + " not found");
            }
            Long stored = snapshot.getLong("quantity");
            int current = stored == null ? 0 : stored.intValue();
            int next = newQuantity.applyAsInt(current);
            if (next < 0) {
                throw new IllegalStateException("Stock for " + productId + " cannot become negative (" + next + ")");
            }
            tx.update(ref, "quantity", next);
            return next;
        }));
    }

    // ---------------------------------------------------------------- helpers

    private static Firestore realDatabase() {
        Firestore db = FirebaseService.getInstance().getDb();
        if (db == null) {
            throw new DataStoreUnavailableException(
                    "Firestore is not initialised (service account key missing or invalid)");
        }
        return db;
    }

    private static boolean isBusinessRuleError(Throwable t) {
        return t instanceof IllegalArgumentException || t instanceof IllegalStateException;
    }

    private static void cancelQuietly(ApiFuture<?> future) {
        if (future != null) {
            future.cancel(true);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static long elapsedMs(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }

    private static long readSetting(String name, long defaultValue) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            long parsed = Long.parseLong(value.trim());
            return parsed > 0 ? parsed : defaultValue;
        } catch (NumberFormatException e) {
            LOGGER.warning(() -> name + "=" + value + " is not a number; using " + defaultValue);
            return defaultValue;
        }
    }
}
