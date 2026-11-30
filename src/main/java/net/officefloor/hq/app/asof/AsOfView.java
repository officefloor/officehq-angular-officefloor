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
 * read puts the kept state back in a transaction of its own that is always rolled back, so it changes
 * nothing in the store, and every read made in it works from that state.
 */
@Service
public class AsOfView {

    /** The query parameter every request of a screen showing an as-of date carries (yyyy-mm-dd). */
    public static final String PARAM = "asOf";

    private final SheetSnapshots snapshots;
    private final TransactionTemplate rolledBack;

    public AsOfView(SheetSnapshots snapshots, PlatformTransactionManager transactions) {
        this.snapshots = snapshots;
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
        LocalDate date = date(asOf);
        if (date == null) {
            return read.get();
        }
        return rolledBack.execute(status -> {
            status.setRollbackOnly();
            snapshots.putBack(sheetId, date);
            return read.get();
        });
    }
}
