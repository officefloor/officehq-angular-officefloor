package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A hold on a person from a date to a date, both inclusive; {@code from} null: from the beginning of time, {@code to} null: no end. */
public record HoldSpan(LocalDate from, LocalDate to) {
    /** Whether the date falls within the hold. */
    public boolean covers(LocalDate date) {
        if (date == null) return false;
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }
}
