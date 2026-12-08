package com.nexus.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.nexus.persistence.DataStoreUnavailableException;

/**
 * Presentation layer: one place that turns a database outage into an honest HTTP answer
 * for every controller (ADR-003 + ADR-005 error format).
 *
 * Response: 503 Service Unavailable
 *   {"code": "DATA_STORE_UNAVAILABLE", "message": "...", "operation": "...", "elapsedMs": 1503}
 */
@RestControllerAdvice
public class ApiErrorHandler {

    @ExceptionHandler(DataStoreUnavailableException.class)
    public ResponseEntity<Map<String, Object>> handleDataStoreUnavailable(DataStoreUnavailableException e) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", DataStoreUnavailableException.CODE);
        body.put("message", "Database unreachable, please try again.");
        body.put("operation", e.getOperation());
        body.put("elapsedMs", e.getElapsedMillis());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
