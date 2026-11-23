package net.officefloor.hq.app.person;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** One of a person's past retirements: retired from its from-date, unretired on its to-date. */
@Embeddable
public class PastRetirement {

    @Column(name = "from_date", nullable = false)
    private LocalDate from;

    @Column(name = "to_date", nullable = false)
    private LocalDate to;

    protected PastRetirement() {
    }

    public PastRetirement(LocalDate from, LocalDate to) {
        this.from = from;
        this.to = to;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    /** Whether {@code date} is after the from-date and before the to-date (both ends excluded). */
    public boolean excludes(LocalDate date) {
        return date.isAfter(from) && date.isBefore(to);
    }

    /** The line shown on the person's row: "from to to". */
    public String line() {
        return from + " to " + to;
    }
}
