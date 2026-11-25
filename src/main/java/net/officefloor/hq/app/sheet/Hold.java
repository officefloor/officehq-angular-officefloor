package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A hold of a person: from a date, to a date (both inclusive; {@code to} null: no end), as yyyy-MM-dd. */
public record Hold(String from, String to) {

    /** Whether a date falls within this hold. */
    public boolean covers(LocalDate date) {
        return !date.isBefore(LocalDate.parse(from)) && (to == null || !date.isAfter(LocalDate.parse(to)));
    }
}
