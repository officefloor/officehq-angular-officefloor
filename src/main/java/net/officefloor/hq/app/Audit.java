package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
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

    /** The records that only report figures: they never name who a delegated steward acts for (a SNAPSHOT, written as
     *  part of a today change, does). */
    private static final Set<String> FIGURES_ONLY = Set.of("ROLLUP", "TOTALS", "ALERT");

    private final Path file;
    private final ObjectProvider<SettingsRepository> settings;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, ObjectProvider<SettingsRepository> settings) {
        this.file = Path.of(path);
        this.settings = settings;
    }

    /**
     * Append one audit record. Tests assert the exact line(s) in the file. A record of a change made by a user acting
     * as a steward through a delegation (the sheet's today inside it) ends with {@code for=<the delegating steward>}.
     */
    public void record(String entry) {
        entry = entry + forDelegator(entry);
        java.util.List<String> held = buffer.get();
        if (held != null) {
            held.add(entry);
            return;
        }
        append(entry);
    }

    /** Lines recorded on this thread while a change that may yet be undone is held back (null: none). */
    private final ThreadLocal<java.util.List<String>> buffer = new ThreadLocal<>();

    /**
     * Hold back the records this thread makes until {@link #release} writes them or {@link #discard} drops them —
     * for a change that is undone as a whole when any part of it is refused.
     */
    public void hold() {
        buffer.set(new java.util.ArrayList<>());
    }

    /** Write the held-back records, in the order they were made, and stop holding. */
    public void release() {
        java.util.List<String> held = buffer.get();
        buffer.remove();
        if (held != null) {
            held.forEach(this::append);
        }
    }

    /** Drop the held-back records and stop holding. */
    public void discard() {
        buffer.remove();
    }

    private synchronized void append(String entry) {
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

    /** " for=<steward>" when the record's user acts by a delegation on its sheet now; "" otherwise. */
    private String forDelegator(String entry) {
        String[] parts = entry.split(" ", 4);
        if (parts.length < 3 || FIGURES_ONLY.contains(parts[0])
                || !parts[1].startsWith("sheet=") || !parts[2].startsWith("by=")) {
            return "";
        }
        SettingsRepository repository = settings.getIfAvailable();
        if (repository == null) {
            return "";
        }
        String sheetId = parts[1].substring("sheet=".length());
        String user = parts[2].substring("by=".length());
        if (repository.assignedRoleOf(sheetId, user) == Role.STEWARD) {
            return "";
        }
        return repository.delegatorOf(sheetId, user).map(d -> " for=" + d).orElse("");
    }

    /**
     * The lines the file holds for the sheet, exactly as written, in file order. Read from the file itself: the viewer
     * is not a second record.
     */
    public synchronized java.util.List<String> linesOf(String sheetId) {
        if (!Files.exists(file)) {
            return java.util.List.of();
        }
        String token = "sheet=" + sheetId;
        try (java.util.stream.Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
            return lines.filter(line -> {
                String[] parts = line.split(" ", 3);
                return parts.length >= 2 && parts[1].equals(token);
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
