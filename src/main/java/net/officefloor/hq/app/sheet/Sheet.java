package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/**
 * A sheet, identified by the id a person types to load it, with its own "today" (yyyy-MM-dd) and whether it is
 * archived (everything visible, every change refused).
 */
public record Sheet(String id, String today, boolean archived) {

    public Sheet(String id, LocalDate today, boolean archived) {
        this(id, today.toString(), archived);
    }

    /** The sheet's today as a date: use it, never the real clock, for any date decision. */
    public LocalDate todayDate() {
        return LocalDate.parse(today);
    }
}
