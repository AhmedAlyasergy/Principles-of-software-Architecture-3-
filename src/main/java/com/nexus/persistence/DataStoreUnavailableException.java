package com.nexus.persistence;

/**
 * Thrown by {@link FirestoreGateway} when Firestore does not answer in time
 * (after the timeout and the one retry), or is not set up at all.
 *
 * ADR-003: the API turns this into HTTP 503 with the code DATA_STORE_UNAVAILABLE.
 */
public class DataStoreUnavailableException extends RuntimeException {

    public static final String CODE = "DATA_STORE_UNAVAILABLE";

    private final String operation;
    private final long elapsedMillis;

    public DataStoreUnavailableException(String operation, long elapsedMillis, Throwable cause) {
        super(CODE + ": '" + operation + "' failed after " + elapsedMillis + " ms"
                + (cause == null ? "" : " (" + describe(cause) + ")"), cause);
        this.operation = operation;
        this.elapsedMillis = elapsedMillis;
    }

    public DataStoreUnavailableException(String message) {
        super(CODE + ": " + message);
        this.operation = "init";
        this.elapsedMillis = 0;
    }

    public String getOperation() {
        return operation;
    }

    public long getElapsedMillis() {
        return elapsedMillis;
    }

    private static String describe(Throwable t) {
        String msg = t.getMessage();
        return t.getClass().getSimpleName() + (msg == null ? "" : ": " + msg);
    }
}
