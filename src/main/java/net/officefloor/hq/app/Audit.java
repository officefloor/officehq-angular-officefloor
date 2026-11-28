package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.beans.factory.annotation.Value;
import net.officefloor.hq.app.setting.SettingRepository;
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

    /** Lines that only report figures: never marked as made for a delegating steward. */
    private static final java.util.Set<String> REPORTS = java.util.Set.of("ROLLUP", "TOTALS", "ALERT");

    private final Path file;
    private final SettingRepository settings;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, SettingRepository settings) {
        this.file = Path.of(path);
        this.settings = settings;
    }

    /**
     * Append one audit record. Tests assert the exact line(s) in the file. A change made by a user
     * while a delegation of the steward role to them is in force ends with {@code for=<the steward who
     * delegated>} (not a line that only reports figures).
     */
    public synchronized void record(String entry) {
        java.util.List<String> held = HELD.get();
        if (held != null) held.add(entry + forSuffix(entry));
        else write(entry + forSuffix(entry));
    }

    /** Records held back on this thread while an all-or-nothing change runs (null when none is held). */
    private static final ThreadLocal<java.util.List<String>> HELD = new ThreadLocal<>();

    /** Hold back this thread's records until {@link #release} writes them or {@link #discard} drops them. */
    public void hold() {
        HELD.set(new java.util.ArrayList<>());
    }

    /** Write the records held back on this thread, in order, and stop holding. */
    public synchronized void release() {
        java.util.List<String> held = HELD.get();
        HELD.remove();
        if (held != null) for (String line : held) write(line);
    }

    /** Drop the records held back on this thread (the change was refused) and stop holding. */
    public void discard() {
        HELD.remove();
    }

    private String forSuffix(String entry) {
        String[] parts = entry.split(" ");
        if (parts.length < 3 || REPORTS.contains(parts[0])) return "";
        String sheet = null, by = null;
        for (String p : parts) {
            if (sheet == null && p.startsWith("sheet=")) sheet = p.substring(6);
            else if (by == null && p.startsWith("by=")) by = p.substring(3);
        }
        if (sheet == null || by == null) return "";
        String delegator = settings.delegator(sheet, by);
        return delegator == null ? "" : " for=" + delegator;
    }

    private void write(String entry) {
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

    /** Every line the file holds for the sheet, in file order (read straight from the file). */
    public synchronized java.util.List<String> linesFor(String sheet) {
        if (!Files.exists(file)) return java.util.List.of();
        try {
            String tag = "sheet=" + sheet;
            java.util.List<String> out = new java.util.ArrayList<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] parts = line.split(" ", 3);
                if (parts.length >= 2 && parts[1].equals(tag)) out.add(line);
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
