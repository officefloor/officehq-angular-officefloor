package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingRepository;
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

    /** The lines that only report figures: they never carry for=. */
    private static final Set<String> FIGURES_ONLY = Set.of("ROLLUP", "TOTALS", "ALERT");

    private final Path file;
    private final ObjectProvider<SettingRepository> settings;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, ObjectProvider<SettingRepository> settings) {
        this.file = Path.of(path);
        this.settings = settings;
    }

    /**
     * Append one audit record. Tests assert the exact line(s) in the file. A change made by a user
     * acting as a steward by delegation ends with for=<the steward who delegated>, except for the
     * lines that only report figures.
     */
    public void record(String entry) {
        entry = withFor(entry);
        List<String> held = this.held.get();
        if (held != null) {
            held.add(entry);
            return;
        }
        write(entry);
    }

    /** Lines recorded on this thread while a change is held, kept back until it is released. */
    private final ThreadLocal<List<String>> held = new ThreadLocal<>();

    /**
     * Holds back the lines this thread records until {@link #release} writes them (or {@link #discard}
     * drops them): for a change that may yet be refused after it has started recording.
     */
    public void hold() {
        held.set(new ArrayList<>());
    }

    /** Writes the lines held back on this thread, in the order they were recorded, and stops holding. */
    public void release() {
        List<String> lines = held.get();
        held.remove();
        if (lines != null) {
            for (String line : lines) write(line);
        }
    }

    /** Drops the lines held back on this thread (the change was refused) and stops holding. */
    public void discard() {
        held.remove();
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

    private String withFor(String entry) {
        String[] fields = entry.split(" ");
        if (fields.length < 3 || FIGURES_ONLY.contains(fields[0]) || entry.contains(" for=")) return entry;
        String sheet = null;
        String by = null;
        for (String f : fields) {
            if (sheet == null && f.startsWith("sheet=")) sheet = f.substring(6);
            else if (by == null && f.startsWith("by=")) by = f.substring(3);
        }
        SettingRepository repository = settings.getIfAvailable();
        if (sheet == null || by == null || repository == null) return entry;
        String steward = repository.delegatorOf(sheet, by);
        return steward == null ? entry : entry + " for=" + steward;
    }

    /** A name= or person= field: its value runs to the next " key=" field or the end of the line. */
    private static final Pattern PERSON_FIELD = Pattern.compile("(?:^| )(?:name|person)=(.*?)(?= [^ =]+=|$)");

    /**
     * The lines of a sheet exactly as the file holds them, newest first. With a name (compared as
     * names are: case and surrounding spaces ignored), only the lines carrying name=<it> or
     * person=<it>. Reads the file; writes nothing.
     */
    public synchronized List<String> linesFor(String sheet, String name) {
        String key = name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
        List<String> all;
        try {
            if (!Files.exists(file)) return List.of();
            all = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String field = "sheet=" + sheet;
        List<String> out = new ArrayList<>();
        for (String line : all) {
            if (!List.of(line.split(" ")).contains(field)) continue;
            if (!key.isEmpty() && !aboutPerson(line, key)) continue;
            out.add(line);
        }
        Collections.reverse(out);
        return out;
    }

    /**
     * A claim's timeline: the sheet's lines about it exactly as the file holds them, newest first. With a
     * number, the lines carrying number=<it>; without one, the lines carrying no number that name its
     * person, amount and date together. Reads the file; writes nothing.
     */
    public List<String> claimLines(String sheet, String number, String person, String amount, String date) {
        List<String> out = new ArrayList<>();
        String key = person == null ? "" : person.strip().toLowerCase(Locale.ROOT);
        for (String line : linesFor(sheet, null)) {
            List<String> fields = List.of(line.split(" "));
            if (number != null) {
                if (fields.contains("number=" + number)) out.add(line);
                continue;
            }
            if (fields.stream().anyMatch(f -> f.startsWith("number="))) continue;
            if (fields.contains("amount=" + amount) && fields.contains("date=" + date) && aboutPerson(line, key)) {
                out.add(line);
            }
        }
        return out;
    }

    /**
     * The sheet's activity: for every user (by=) and every event (the line's first word) in the sheet's
     * lines, one line "<user> <EVENT> <count>", sorted by user then event. Reads the file; writes nothing.
     */
    public List<String> activityFor(String sheet) {
        java.util.TreeMap<String, java.util.TreeMap<String, Integer>> counts = new java.util.TreeMap<>();
        for (String line : linesFor(sheet, null)) {
            String[] fields = line.split(" ");
            if (fields.length == 0 || fields[0].isEmpty()) continue;
            String by = null;
            for (String f : fields) {
                if (f.startsWith("by=")) {
                    by = f.substring(3);
                    break;
                }
            }
            if (by == null || by.isEmpty()) continue;
            counts.computeIfAbsent(by, k -> new java.util.TreeMap<>()).merge(fields[0], 1, Integer::sum);
        }
        List<String> out = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> out.add(user + " " + event + " " + n)));
        return out;
    }

    private static boolean aboutPerson(String line, String key) {
        Matcher m = PERSON_FIELD.matcher(line);
        while (m.find()) {
            if (m.group(1).strip().toLowerCase(Locale.ROOT).equals(key)) return true;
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
