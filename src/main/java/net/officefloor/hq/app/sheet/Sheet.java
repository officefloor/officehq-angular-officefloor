package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A sheet, identified by the id a person types to load it, with its own "today" (yyyy-MM-dd). */
public record Sheet(String id, String today) {

    public Sheet(String id, LocalDate today) {
        this(id, today.toString());
    }

    /** The sheet's today as a date: use it, never the real clock, for any date decision. */
    public LocalDate todayDate() {
        return LocalDate.parse(today);
    }
}
