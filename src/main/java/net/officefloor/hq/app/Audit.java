package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Audit sink: appends one record per line to a KNOWN FILE (app.audit.file, default .run/audit.log)
 * so tests can assert side-effects by reading that file — the second test-assertion channel
 * alongside the UI. The file path + one-record-per-line format is a stable contract, like
 * data-testid: features may be rewritten as long as they keep emitting the agreed records.
 *
 * Inject this bean into any feature that must record an audit entry. Each write flushes (append +
 * SYNC) so a test reads the record immediately.
 */
@Service
public class Audit {

    private final Path file;

    private final ObjectProvider<AuditAttribution> attributions;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path,
            ObjectProvider<AuditAttribution> attributions) {
        this.file = Path.of(path);
        this.attributions = attributions;
    }

    /**
     * Append one audit record. Tests assert the exact line(s) in the file. A record of the form
     * {@code EVENT sheet=<id> by=<user> ...} is ended with any field an {@link AuditAttribution} gives it.
     */
    public synchronized void record(String entry) {
        entry = attribute(entry);
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, entry + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.SYNC);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String attribute(String entry) {
        String[] parts = entry.split(" ", 4);
        if (parts.length < 3 || !parts[1].startsWith("sheet=") || !parts[2].startsWith("by=")) {
            return entry;
        }
        String event = parts[0];
        String sheetId = parts[1].substring("sheet=".length());
        String user = parts[2].substring("by=".length());
        StringBuilder line = new StringBuilder(entry);
        for (AuditAttribution a : attributions) {
            String field = a.suffix(event, sheetId, user);
            if (field != null && !field.isEmpty()) {
                line.append(' ').append(field);
            }
        }
        return line.toString();
    }

    /**
     * The lines the file holds for a sheet (those whose second field is {@code sheet=<id>}), in file order,
     * exactly as written. Reads the file; keeps no copy of its own.
     */
    public synchronized java.util.List<String> linesFor(String sheetId) {
        if (!Files.exists(file)) {
            return java.util.List.of();
        }
        String token = "sheet=" + sheetId;
        try {
            java.util.List<String> out = new java.util.ArrayList<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.endsWith("\r")) {
                    line = line.substring(0, line.length() - 1);
                }
                String[] parts = line.split(" ", 3);
                if (parts.length >= 2 && parts[1].equals(token)) {
                    out.add(line);
                }
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Truncate the audit file (called by /__test__/reset for per-spec isolation). */
    public synchronized void clear() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
