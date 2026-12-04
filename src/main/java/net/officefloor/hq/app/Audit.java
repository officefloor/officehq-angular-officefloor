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
import net.officefloor.hq.app.settings.SettingsStore;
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
    private static final Pattern HEAD = Pattern.compile("^(\\S+) sheet=(\\S+) by=(.*)$");

    private final Path file;
    private final ObjectProvider<SettingsStore> settings;

    public Audit(@Value("${app.audit.file:.run/audit.log}") String path, ObjectProvider<SettingsStore> settings) {
        this.file = Path.of(path);
        this.settings = settings;
    }

    /**
     * Append one audit record. Tests assert the exact line(s) in the file. A change made by a user acting
     * as a steward through a delegation that covers the sheet's today ends with for=&lt;the delegating steward&gt;.
     */
    public void record(String entry) {
        String line = entry + forDelegator(entry);
        List<String> held = HELD.get();
        if (held != null) {
            held.add(line);
            return;
        }
        synchronized (this) {
            write(line);
        }
    }

    /** Records held back on this thread while a change that may still be refused runs; null when none. */
    private static final ThreadLocal<List<String>> HELD = new ThreadLocal<>();

    /**
     * Run a change whose records are held back until it is done: written, in order, when it completes; dropped
     * when it is refused (throws), so a refused change writes nothing to the audit file.
     */
    public <T, E extends Exception> T held(HeldChange<T, E> change) throws E {
        List<String> outer = HELD.get();
        List<String> lines = new java.util.ArrayList<>();
        HELD.set(lines);
        T result;
        try {
            result = change.run();
        } finally {
            HELD.set(outer);
        }
        for (String line : lines) {
            if (outer != null) {
                outer.add(line);
            } else {
                synchronized (this) {
                    write(line);
                }
            }
        }
        return result;
    }

    /** A change run by {@link #held}. */
    @FunctionalInterface
    public interface HeldChange<T, E extends Exception> {
        T run() throws E;
    }

    /** " for=<steward>" when the line's user acts through a delegation on the sheet's today; else "". */
    private String forDelegator(String entry) {
        Matcher m = HEAD.matcher(entry);
        if (!m.matches() || FIGURES_ONLY.contains(m.group(1))) {
            return "";
        }
        SettingsStore store = settings.getIfAvailable();
        if (store == null) {
            return "";
        }
        String sheet = m.group(2);
        String rest = m.group(3);
        for (String user : store.delegations(sheet).stream().map(d -> d.user()).distinct().toList()) {
            if (rest.equals(user) || rest.startsWith(user + " ")) {
                String steward = store.delegator(sheet, user);
                if (steward != null && !SettingsStore.STEWARD.equals(store.assignedRole(sheet, user))) {
                    return " for=" + steward;
                }
            }
        }
        return "";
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

    /** A field's key at a word start: "<key>=" (a field value runs up to the next one, or the end). */
    private static final Pattern FIELD = Pattern.compile("(?:^| )([A-Za-z][A-Za-z0-9_-]*)=");

    /**
     * The audit lines of one sheet exactly as the file holds them, newest first. With a non-blank
     * name, only the lines whose name= or person= field is that name (case and surrounding spaces ignored).
     */
    public synchronized List<String> lines(String sheet, String name) {
        List<String> all;
        try {
            all = Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String wanted = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String line : all) {
            Matcher m = HEAD.matcher(line);
            if (!m.matches() || !m.group(2).equals(sheet)) {
                continue;
            }
            if (!wanted.isEmpty() && !aboutPerson(line, wanted)) {
                continue;
            }
            out.add(line);
        }
        Collections.reverse(out);
        return out;
    }

    /**
     * The audit lines about one claim, exactly as the file holds them, newest first: with a number, the
     * sheet's lines carrying number=&lt;it&gt;; with none, the sheet's lines carrying no number whose person=,
     * amount= and date= are the claim's (the person's name compared ignoring case and surrounding spaces).
     */
    public List<String> claimLines(String sheet, String number, String person, String amount, String date) {
        List<String> out = new ArrayList<>();
        for (String line : lines(sheet, null)) {
            java.util.Map<String, String> f = fields(line);
            if (number != null && !number.isBlank()) {
                if (number.equals(f.get("number"))) {
                    out.add(line);
                }
            } else if (!f.containsKey("number") && f.get("person") != null
                    && f.get("person").toLowerCase(Locale.ROOT).equals(person.trim().toLowerCase(Locale.ROOT))
                    && amount.equals(f.get("amount")) && date.equals(f.get("date"))) {
                out.add(line);
            }
        }
        return out;
    }

    /** A line's fields by key (the first of each key), each value trimmed. */
    private static java.util.Map<String, String> fields(String line) {
        Matcher m = FIELD.matcher(line);
        List<int[]> keys = new ArrayList<>();
        List<String> names = new ArrayList<>();
        while (m.find()) {
            keys.add(new int[] { m.start(), m.end() });
            names.add(m.group(1));
        }
        java.util.Map<String, String> out = new java.util.HashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            int end = i + 1 < keys.size() ? keys.get(i + 1)[0] : line.length();
            out.putIfAbsent(names.get(i), line.substring(keys.get(i)[1], end).trim());
        }
        return out;
    }

    private static boolean aboutPerson(String line, String wanted) {
        Matcher m = FIELD.matcher(line);
        List<int[]> keys = new ArrayList<>();
        List<String> names = new ArrayList<>();
        while (m.find()) {
            keys.add(new int[] { m.start(), m.end() });
            names.add(m.group(1));
        }
        for (int i = 0; i < keys.size(); i++) {
            String key = names.get(i);
            if (!key.equals("name") && !key.equals("person")) {
                continue;
            }
            int end = i + 1 < keys.size() ? keys.get(i + 1)[0] : line.length();
            String value = line.substring(keys.get(i)[1], end).trim().toLowerCase(Locale.ROOT);
            if (value.equals(wanted)) {
                return true;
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
