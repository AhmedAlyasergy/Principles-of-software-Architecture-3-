package com.nexus.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Logger;

/**
 * Audit trail for security events (ADR-004 / Security scenario):
 * LOGIN_SUCCESS, LOGIN_FAILED, LOGOUT, UNAUTHENTICATED (401), ACCESS_DENIED (403).
 *
 * Written to the application log and to security_audit.csv in the working directory
 * (in Docker: /app/data, kept in the nexus-data volume).
 */
public class SecurityAuditLog {

    private static final Logger LOGGER = Logger.getLogger(SecurityAuditLog.class.getName());
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path file;

    public SecurityAuditLog() {
        this(Paths.get("security_audit.csv"));
    }

    public SecurityAuditLog(Path file) {
        this.file = file;
    }

    public void record(String event, String user, String method, String path, String detail) {
        String line = String.join(",",
                csv(LocalDateTime.now().format(TS)), csv(event), csv(user),
                csv(method), csv(path), csv(detail));
        LOGGER.info(() -> "[SECURITY] " + event + " user=" + user + " " + method + " " + path + " " + detail);
        write(line);
    }

    private synchronized void write(String line) {
        try {
            if (!Files.exists(file)) {
                Files.writeString(file, "timestamp,event,user,method,path,detail" + System.lineSeparator(),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
            Files.writeString(file, line + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            // The log line above is still written; a missing file must not block the request.
        }
    }

    private static String csv(String value) {
        String v = value == null ? "" : value;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
