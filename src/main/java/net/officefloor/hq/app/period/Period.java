package net.officefloor.hq.app.period;

import java.time.LocalDate;

/**
 * A period on a sheet: a name unique on the sheet and a from and to date, both inclusive; once closed, its
 * due-total (in cents) is fixed as it was when closed.
 */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
        Long closedTotalCents) {

    public Period(long id, String sheetId, String name, LocalDate from, LocalDate to) {
        this(id, sheetId, name, from, to, false, null);
    }

    /** Whether this period shares a day with the dates from..to (inclusive). */
    public boolean overlaps(LocalDate otherFrom, LocalDate otherTo) {
        return !from.isAfter(otherTo) && !otherFrom.isAfter(to);
    }

    /** Whether the date falls inside this period (inclusive). */
    public boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /** This period closed with its due-total fixed at the given cents. */
    public Period closedWith(long totalCents) {
        return new Period(id, sheetId, name, from, to, true, totalCents);
    }

    /** This period reopened: its due-total live again. */
    public Period reopened() {
        return new Period(id, sheetId, name, from, to, false, null);
    }
}
