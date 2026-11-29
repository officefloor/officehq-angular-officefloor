package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A person's flag as stored: the reason and the inclusive until-date. */
public record PersonFlag(long personId, String reason, LocalDate until) {

    /** Whether the flag is in force on the day: on or before its until-date. */
    public boolean inForceOn(LocalDate day) {
        return day != null && !day.isAfter(until);
    }
}
