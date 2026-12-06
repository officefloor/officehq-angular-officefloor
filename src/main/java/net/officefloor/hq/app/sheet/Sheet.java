package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/**
 * A sheet, identified by the id a person types to load it, with its own "today" (yyyy-MM-dd) and whether it is
 * archived (everything visible, every change refused), and, as shown, the number of its last bulk-settle batch
 * ("" when none).
 */
public record Sheet(String id, String today, boolean archived, String lastBatch) {

    /** A sheet shown with no last bulk-settle batch. */
    public Sheet(String id, String today, boolean archived) {
        this(id, today, archived, "");
    }

    public Sheet(String id, LocalDate today, boolean archived) {
        this(id, today.toString(), archived);
    }

    /** The same sheet shown with the number of its last bulk-settle batch (0 or less: "", none). */
    public Sheet withLastBatch(int batch) {
        return new Sheet(id, today, archived, batch > 0 ? String.valueOf(batch) : "");
    }

    /** The sheet's today as a date: use it, never the real clock, for any date decision. */
    public LocalDate todayDate() {
        return LocalDate.parse(today);
    }
}
