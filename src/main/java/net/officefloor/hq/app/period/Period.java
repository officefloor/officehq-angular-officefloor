package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.Map;

/**
 * A period on a sheet: a name unique on the sheet and a from and to date, both inclusive; once closed, its
 * due-total (in cents) is fixed as it was when closed, as is each person's due-total for it (by person id; a
 * person without one shows 0.00).
 */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
        Long closedTotalCents, Map<Long, Long> personTotalCents) {

    public Period(long id, String sheetId, String name, LocalDate from, LocalDate to) {
        this(id, sheetId, name, from, to, false, null, Map.of());
    }

    /** Whether this period shares a day with the dates from..to (inclusive). */
    public boolean overlaps(LocalDate otherFrom, LocalDate otherTo) {
        return !from.isAfter(otherTo) && !otherFrom.isAfter(to);
    }

    /** Whether the date falls inside this period (inclusive). */
    public boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /** This period closed with each person's due-total (by person id) fixed, and its own as their sum. */
    public Period closedWith(Map<Long, Long> personTotals) {
        long total = personTotals.values().stream().mapToLong(Long::longValue).sum();
        return new Period(id, sheetId, name, from, to, true, total, Map.copyOf(personTotals));
    }

    /** This period reopened: its due-total live again. */
    public Period reopened() {
        return new Period(id, sheetId, name, from, to, false, null, Map.of());
    }
}
