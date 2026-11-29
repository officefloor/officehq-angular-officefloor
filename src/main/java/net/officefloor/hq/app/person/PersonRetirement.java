package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A past retirement of a person: the date they were retired from and the day they were unretired. */
public record PersonRetirement(LocalDate from, LocalDate to) {

    /** Whether the date falls strictly between the from-date and the day unretired. */
    public boolean covers(LocalDate date) {
        return date.isAfter(from) && date.isBefore(to);
    }
}
