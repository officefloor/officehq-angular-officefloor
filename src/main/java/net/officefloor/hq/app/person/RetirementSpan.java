package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A past retirement of a person: from its date to the day they were unretired. */
public record RetirementSpan(LocalDate from, LocalDate to) {

    /** Whether the date is strictly after the from-date and strictly before the to-date. */
    public boolean within(LocalDate date) {
        return date != null && date.isAfter(from) && date.isBefore(to);
    }
}
