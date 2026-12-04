package net.officefloor.hq.app.period;

import java.time.LocalDate;

/** A period on a sheet: a name unique on the sheet and a from and to date, both inclusive. */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to) {

    /** Whether this period shares a day with the dates from..to (inclusive). */
    public boolean overlaps(LocalDate otherFrom, LocalDate otherTo) {
        return !from.isAfter(otherTo) && !otherFrom.isAfter(to);
    }
}
