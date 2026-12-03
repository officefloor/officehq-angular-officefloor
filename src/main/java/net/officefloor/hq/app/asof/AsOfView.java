package net.officefloor.hq.app.asof;

import java.time.LocalDate;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reads the sheet as a signed-in user's screen shows it: as it stands, or — while that screen has an as-of
 * date — as it stood at the end of that date, with the date standing in for the sheet's today. The as-of
 * read puts the kept state back (the sheet's and that of the sheets its rates fall back to: its parents and the sheet it was cloned from) in a transaction of its own that is always rolled back, so it changes
 * nothing in the store, and every read made in it works from that state.
 */
@Service
public class AsOfView {

    /** The query parameter every request of a screen showing an as-of date carries (yyyy-mm-dd). */
    public static final String PARAM = "asOf";

    /**
     * The query parameter every read of a screen showing a preview date carries (yyyy-mm-dd): the figures are read
     * as if that date were the sheet's today, over the sheet's records as they stand (or as of the as-of date), in a
     * transaction that is always rolled back — so nothing a change of today does (snapshots, scores, auto-closing)
     * happens, and nothing is written.
     */
    public static final String PREVIEW = "preview";

    private final SheetSnapshots snapshots;
    private final TransactionTemplate rolledBack;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final net.officefloor.hq.app.rate.RateRepository rates;

    public AsOfView(SheetSnapshots snapshots, PlatformTransactionManager transactions,
            org.springframework.jdbc.core.JdbcTemplate jdbc, net.officefloor.hq.app.rate.RateRepository rates) {
        this.snapshots = snapshots;
        this.rates = rates;
        this.jdbc = jdbc;
        this.rolledBack = new TransactionTemplate(transactions);
        this.rolledBack.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** The date of an as-of parameter; null when it is blank or not a date. */
    public static LocalDate date(String asOf) {
        if (asOf == null || asOf.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(asOf.trim());
        } catch (java.time.format.DateTimeParseException notADate) {
            return null;
        }
    }

    /** Read the sheet as it stands (no as-of date) or as it stood at the end of the as-of date. */
    public <T> T read(String sheetId, String asOf, Supplier<T> read) {
        return read(sheetId, java.util.List.of(), asOf, read);
    }

    /**
     * Read the sheet and the other sheets given (its descendants) as they stand (no as-of date) or each as it
     * stood at the end of the as-of date, with that date as each sheet's today.
     */
    public <T> T read(String sheetId, java.util.Collection<String> others, String asOf, Supplier<T> read) {
        return read(sheetId, others, asOf, null, read);
    }

    /** As {@link #read(String, String, Supplier)}, with the preview date (if any) standing in for the sheet's today. */
    public <T> T read(String sheetId, String asOf, String preview, Supplier<T> read) {
        return read(sheetId, java.util.List.of(), asOf, preview, read);
    }

    /**
     * As {@link #read(String, java.util.Collection, String, Supplier)}, and while a preview date is given, with
     * that date standing in for the today of the sheet and of each of the other sheets given.
     */
    public <T> T read(String sheetId, java.util.Collection<String> others, String asOf, String preview,
            Supplier<T> read) {
        LocalDate date = date(asOf);
        LocalDate previewDate = date(preview);
        if (date == null && previewDate == null) {
            return read.get();
        }
        if (date == null) {
            return rolledBack.execute(status -> {
                status.setRollbackOnly();
                previewOn(sheetId, others, previewDate);
                return read.get();
            });
        }
        return rolledBack.execute(status -> {
            status.setRollbackOnly();
            boolean held = snapshots.putBack(sheetId, date);
            for (String other : others) {
                if (!other.equals(sheetId)) {
                    snapshots.putBack(other, date);
                }
            }
            // the parents whose rates the sheet falls back to are read as they stood then, too; a parent with nothing
            // kept by then is taken as it stands, unless the sheet itself held nothing then (it fell back to nothing)
            for (String current : rates.fallbacks(sheetId)) {
                if (others.contains(current)) {
                    continue;
                }
                if (held) {
                    snapshots.putBackParent(current, date);
                } else {
                    snapshots.putBack(current, date);
                }
            }
            if (previewDate != null) {
                previewOn(sheetId, others, previewDate);
            }
            return read.get();
        });
    }

    /** Only inside a rolled-back transaction: the date stands in for the today of the sheet and the others. */
    private void previewOn(String sheetId, java.util.Collection<String> others, LocalDate date) {
        java.sql.Date day = java.sql.Date.valueOf(date);
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", day, sheetId);
        for (String other : others) {
            jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", day, other);
        }
    }
}
