package net.officefloor.hq.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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
        write(entry);
        Matcher m = HEAD.matcher(entry);
        SheetHistory sheets = history.getIfAvailable();
        if (m.find() && sheets != null) sheets.capture(m.group(2));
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

    /** Truncate the audit file (called by /__test__/reset for per-spec isolation). */
    public synchronized void clear() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
