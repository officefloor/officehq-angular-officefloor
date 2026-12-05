package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A person's flag as set: its reason and its until-date (inclusive). */
public record PersonFlag(String reason, LocalDate until) {

    /** Whether the flag is in force on a date: on or before its until-date. */
    public boolean inForceOn(LocalDate date) {
        return !date.isAfter(until);
    }
}
