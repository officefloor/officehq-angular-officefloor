package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import net.officefloor.hq.app.settings.DelegationRepository;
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
    private final DelegationRepository delegations;

    /** The lines that only report figures: they never carry who a delegated steward acts for. */
    private static final Set<String> FIGURES = Set.of("ROLLUP", "TOTALS", "ALERT");

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, DelegationRepository delegations) {
        this.file = Path.of(path);
        this.delegations = delegations;
    }

    /** The lines held back on this thread while an all-or-nothing change runs (null: none held). */
    private final ThreadLocal<java.util.List<String>> held = new ThreadLocal<>();

    /** Hold back every line this thread records until {@link #release()} (written) or {@link #drop()} (discarded). */
    public void hold() {
        held.set(new java.util.ArrayList<>());
    }

    /** Write, in order, the lines held back on this thread, and stop holding. */
    public void release() {
        java.util.List<String> lines = held.get();
        held.remove();
        if (lines != null) {
            lines.forEach(this::record);
        }
    }

    /** Discard the lines held back on this thread (the change was refused), and stop holding. */
    public void drop() {
        held.remove();
    }

    /** Append one audit record. Tests assert the exact line(s) in the file. */
    public void record(String entry) {
        java.util.List<String> lines = held.get();
        if (lines != null) {
            lines.add(entry);
            return;
        }
        write(entry);
    }

    private synchronized void write(String entry) {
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
     * Append a record for a change to a sheet: the event, then {@code sheet=<id>} and
     * {@code by=<user>}, then each field as given (already in {@code key=value} form).
     */
    public void change(String event, String sheetId, String user, String... fields) {
        StringBuilder line = new StringBuilder(event).append(" sheet=").append(sheetId).append(" by=").append(user);
        for (String field : fields) {
            line.append(' ').append(field);
        }
        if (!FIGURES.contains(event)) {
            // a user acting as a steward by delegation: the change is made for the steward who delegated
            delegations.delegatorOf(sheetId, user).ifPresent(by -> line.append(" for=").append(by));
        }
        record(line.toString());
    }

    /**
     * The lines the file holds for a sheet, newest first, exactly as written. With a name, only the
     * lines about that person: those carrying {@code name=<name>} or {@code person=<name>}, compared
     * as names are compared (case and surrounding spaces ignored).
     */
    public synchronized java.util.List<String> linesFor(String sheetId, String name) {
        java.util.List<String> all;
        try {
            all = Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : java.util.List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String sheetField = "sheet=" + sheetId;
        String key = name == null ? "" : name.trim().toLowerCase(java.util.Locale.ROOT);
        java.util.List<String> out = new java.util.ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            String line = all.get(i);
            if (line.isEmpty()) continue;
            String[] tokens = line.split(" ", 3);
            if (tokens.length < 2 || !tokens[1].equals(sheetField)) continue;
            if (!key.isEmpty() && !isAbout(line, key)) continue;
            out.add(line);
        }
        return out;
    }

    /**
     * A claim's timeline: the lines the file holds for a sheet, newest first, exactly as written. For a claim
     * with a number, those carrying {@code number=<number>}; for one with none, those carrying no number that
     * name its person, amount and date together ({@code person=}, {@code amount=}, {@code date=}).
     */
    public synchronized java.util.List<String> claimLines(String sheetId, String number, String person, String amount,
            String date) {
        java.util.List<String> all;
        try {
            all = Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : java.util.List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String sheetField = "sheet=" + sheetId;
        String key = person == null ? "" : person.trim().toLowerCase(java.util.Locale.ROOT);
        java.util.List<String> out = new java.util.ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            String line = all.get(i);
            if (line.isEmpty()) continue;
            String[] tokens = line.split(" ", 3);
            if (tokens.length < 2 || !tokens[1].equals(sheetField)) continue;
            java.util.Map<String, String> f = fields(line);
            boolean about;
            if (number != null && !number.isBlank()) {
                about = number.equals(f.get("number"));
            } else {
                String named = f.get("person");
                about = !f.containsKey("number") && named != null
                        && named.toLowerCase(java.util.Locale.ROOT).equals(key) && amount.equals(f.get("amount"))
                        && date.equals(f.get("date"));
            }
            if (about) out.add(line);
        }
        return out;
    }

    /** A line's fields (after the event), each value trimmed and running up to the next field; the first of a key wins. */
    private static java.util.Map<String, String> fields(String line) {
        java.util.regex.Matcher m = FIELD.matcher(line);
        java.util.List<int[]> spans = new java.util.ArrayList<>();
        java.util.List<String> keys = new java.util.ArrayList<>();
        while (m.find()) {
            spans.add(new int[] { m.start(), m.end() });
            keys.add(m.group(1));
        }
        java.util.Map<String, String> out = new java.util.HashMap<>();
        for (int i = 0; i < spans.size(); i++) {
            int end = i + 1 < spans.size() ? spans.get(i + 1)[0] : line.length();
            out.putIfAbsent(keys.get(i), line.substring(spans.get(i)[1], end).trim());
        }
        return out;
    }

    private static final java.util.regex.Pattern FIELD = java.util.regex.Pattern.compile(" ([A-Za-z][A-Za-z0-9-]*)=");

    /** Whether a line carries name=<key> or person=<key>; a value runs up to the next field. */
    private static boolean isAbout(String line, String key) {
        java.util.regex.Matcher m = FIELD.matcher(line);
        java.util.List<int[]> fields = new java.util.ArrayList<>();
        java.util.List<String> keys = new java.util.ArrayList<>();
        while (m.find()) {
            fields.add(new int[] { m.start(), m.end() });
            keys.add(m.group(1));
        }
        for (int i = 0; i < fields.size(); i++) {
            String k = keys.get(i);
            if (!k.equals("name") && !k.equals("person")) continue;
            int end = i + 1 < fields.size() ? fields.get(i + 1)[0] : line.length();
            String value = line.substring(fields.get(i)[1], end).trim().toLowerCase(java.util.Locale.ROOT);
            if (value.equals(key)) return true;
        }
        return false;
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
