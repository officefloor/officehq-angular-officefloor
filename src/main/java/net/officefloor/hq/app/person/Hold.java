package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** One of a person's holds: from its from-date to its to-date, both inclusive (to null: open-ended). */
public record Hold(LocalDate from, LocalDate to) implements java.io.Serializable {

    /** Whether a date falls within the hold. */
    public boolean covers(LocalDate date) {
        return !date.isBefore(from) && (to == null || !date.isAfter(to));
    }
}
