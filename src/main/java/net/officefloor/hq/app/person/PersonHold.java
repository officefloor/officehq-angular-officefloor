package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.List;

/** A hold on a person: from its from-date to its to-date, both inclusive (no to-date: no end). */
public record PersonHold(LocalDate from, LocalDate to) {

    /** Whether the date falls within the hold. */
    public boolean covers(LocalDate date) {
        return !date.isBefore(from) && (to == null || !date.isAfter(to));
    }

    /** Whether the date falls within any of the holds. */
    public static boolean anyCovers(List<PersonHold> holds, LocalDate date) {
        for (PersonHold h : holds) {
            if (h.covers(date)) return true;
        }
        return false;
    }
}
