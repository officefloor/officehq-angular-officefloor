package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.history.SheetHistory;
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

    /** Lines that only report figures: never marked as made for a delegating steward. */
    private static final Set<String> FIGURES_ONLY = Set.of("ROLLUP", "TOTALS", "ALERT");

    private static final Pattern HEAD = Pattern.compile("^(\\S+) sheet=(\\S+) by=(\\S+)");

    private final Path file;

    /** Records held back on this thread while a change of several steps is under way; null when not holding. */
    private final ThreadLocal<List<String>> held = new ThreadLocal<>();

    private final ObjectProvider<SettingsRepository> settings;

    private final ObjectProvider<SheetHistory> history;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, ObjectProvider<SettingsRepository> settings,
            ObjectProvider<SheetHistory> history) {
        this.file = Path.of(path);
        this.settings = settings;
        this.history = history;
    }

    /**
     * Append one audit record. Tests assert the exact line(s) in the file. A change made by a user acting as a
     * steward by a delegation in force on the sheet's today ends with for=<the steward who delegated>. Every
     * change is audited, so the sheet's history takes its snapshot of the sheet here, as the change stands.
     */
    public void record(String entry) {
        List<String> holding = held.get();
        if (holding != null) {
            holding.add(entry);
            return;
        }
        write(entry);
        Matcher m = HEAD.matcher(entry);
        SheetHistory sheets = history.getIfAvailable();
        if (m.find() && sheets != null) sheets.capture(m.group(2));
    }

    /**
     * Appends one audit record as {@link #record} does, but without the sheet's history taking its snapshot: for a
     * record written part way through a change, when the caller captures the sheet once the change stands.
     */
    public void recordUncaptured(String entry) {
        List<String> holding = held.get();
        if (holding != null) {
            holding.add(entry);
            return;
        }
        write(entry);
    }

    /**
     * Holds this thread's records back from now on, for a change made of several steps that is refused whole when
     * any step is: {@link #release} then writes them in order, {@link #discard} drops them.
     */
    public void hold() {
        held.set(new ArrayList<>());
    }

    /** Writes the records held back since {@link #hold}, in order, and stops holding. */
    public void release() {
        List<String> holding = held.get();
        held.remove();
        if (holding != null) holding.forEach(this::record);
    }

    /** Drops the records held back since {@link #hold} (the change was refused) and stops holding. */
    public void discard() {
        held.remove();
    }

    private synchronized void write(String entry) {
        entry = withDelegator(entry);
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

    private String withDelegator(String entry) {
        Matcher m = HEAD.matcher(entry);
        if (!m.find() || FIGURES_ONLY.contains(m.group(1))) return entry;
        SettingsRepository repository = settings.getIfAvailable();
        if (repository == null) return entry;
        String delegator = repository.delegator(m.group(2), m.group(3));
        return delegator == null ? entry : entry + " for=" + delegator;
    }

    /**
     * The audit lines of a sheet exactly as the file holds them, newest first. With a name, only the lines about
     * that person: those carrying name=<the name> or person=<the name>, compared as names are compared (case and
     * surrounding spaces ignored). Reads the file; it keeps no record of its own.
     */
    public synchronized List<String> lines(String sheetId, String name) {
        List<String> all;
        try {
            all = Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String sheet = sheetId == null ? "" : sheetId.trim();
        String who = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            String line = all.get(i);
            Matcher m = HEAD.matcher(line);
            if (!m.find() || !m.group(2).equals(sheet)) continue;
            if (!who.isEmpty() && !about(line, who)) continue;
            out.add(line);
        }
        return out;
    }

    /**
     * The sheet's activity: for every user and every event in the sheet's audit lines, one line
     * "<user> <EVENT> <count>", sorted by user then event. Reads the file; it keeps no record of its own.
     */
    public synchronized List<String> activity(String sheetId) {
        java.util.TreeMap<String, java.util.TreeMap<String, Integer>> counts = new java.util.TreeMap<>();
        for (String line : lines(sheetId, null)) {
            Matcher m = HEAD.matcher(line);
            if (!m.find()) continue;
            counts.computeIfAbsent(m.group(3), k -> new java.util.TreeMap<>()).merge(m.group(1), 1, Integer::sum);
        }
        List<String> out = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> out.add(user + " " + event + " " + n)));
        return out;
    }

    /**
     * The audit lines about one claim, exactly as the file holds them, newest first: with a number, the lines carrying
     * number=<the number>; without one, the lines naming its person, amount and date together (person=<name>
     * amount=<amount> date=<date>) that carry no number.
     */
    public synchronized List<String> claimLines(String sheetId, String number, String person, String amount,
            String date) {
        List<String> out = new ArrayList<>();
        for (String line : lines(sheetId, null)) {
            if (number != null && !number.isBlank()) {
                if (hasField(line, " number=" + number.trim())) out.add(line);
            } else if (hasField(line, " person=" + person + " amount=" + amount + " date=" + date)
                    && !line.contains(" number=")) {
                out.add(line);
            }
        }
        return out;
    }

    /** Whether the line holds the text as whole fields: followed by a space or the end of the line. */
    private static boolean hasField(String line, String text) {
        int at = line.indexOf(text);
        while (at >= 0) {
            int end = at + text.length();
            if (end == line.length() || line.charAt(end) == ' ') return true;
            at = line.indexOf(text, at + 1);
        }
        return false;
    }

    /** Whether a line carries name=<who> or person=<who> (who already trimmed and lower-cased). */
    private static boolean about(String line, String who) {
        String lower = line.toLowerCase(Locale.ROOT);
        for (String key : new String[] { " name=", " person=" }) {
            int at = lower.indexOf(key);
            while (at >= 0) {
                int start = at + key.length();
                int end = start + who.length();
                if (lower.startsWith(who, start) && (end == lower.length() || lower.charAt(end) == ' ')) return true;
                at = lower.indexOf(key, at + 1);
            }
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
