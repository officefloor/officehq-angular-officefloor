package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.SheetHistory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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

    /** The lines that only report figures: they never carry the for= of a delegation. */
    private static final java.util.Set<String> FIGURES_ONLY = java.util.Set.of("ROLLUP", "TOTALS", "ALERT");

    private final Path file;
    private final ObjectProvider<SettingsStore> settings;
    private final ObjectProvider<SheetHistory> history;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, ObjectProvider<SettingsStore> settings,
            ObjectProvider<SheetHistory> history) {
        this.file = Path.of(path);
        this.settings = settings;
        this.history = history;
    }

    /** Append one audit record. Tests assert the exact line(s) in the file. */
    public synchronized void record(String entry) {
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

    /**
     * Record a change to a sheet: {@code EVENT sheet=<id> by=<user> field...}, fields in the order
     * given, separated by single spaces. Call only once the change has gone through; when a
     * transaction is active the line is written after it commits, so a refused or rolled-back
     * change writes nothing. A change made by a user acting as a steward under a delegation (one
     * covering the sheet's today) ends with {@code for=<the steward who delegated>}, unless the line
     * only reports figures (ROLLUP, TOTALS, ALERT). The sheet as it then stands is recorded in its
     * {@link SheetHistory}.
     */
    public void change(String event, String sheetId, String user, String... fields) {
        StringBuilder line = new StringBuilder(event).append(" sheet=").append(sheetId).append(" by=").append(user);
        for (String field : fields) {
            line.append(' ').append(field);
        }
        if (!FIGURES_ONLY.contains(event)) {
            SettingsStore store = settings.getIfAvailable();
            String delegator = store == null ? null : store.delegator(sheetId, user);
            if (delegator != null) line.append(" for=").append(delegator);
        }
        String entry = line.toString();
        // every change is recorded against the sheet's today, for statements taken as of a date
        SheetHistory sheets = history.getIfAvailable();
        if (sheets != null) sheets.changed(sheetId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    record(entry);
                }
            });
        } else {
            record(entry);
        }
    }

    /**
     * The lines the file holds for one sheet (those whose sheet= field is the sheet's id), exactly as
     * written, in file order. Reads the file; it keeps no copy of its own.
     */
    public synchronized java.util.List<String> lines(String sheetId) {
        if (!Files.exists(file)) return java.util.List.of();
        String token = "sheet=" + sheetId;
        try (java.util.stream.Stream<String> all = Files.lines(file, StandardCharsets.UTF_8)) {
            return all.filter(l -> !l.isEmpty()).filter(l -> {
                String[] parts = l.split(" ", 3);
                return parts.length > 1 && parts[1].equals(token);
            }).toList();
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
