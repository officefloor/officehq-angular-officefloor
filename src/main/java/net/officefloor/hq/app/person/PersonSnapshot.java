package net.officefloor.hq.app.person;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** One of a person's snapshots: their due-total as it stood on the day the sheet's today left. */
@Embeddable
public class PersonSnapshot {

    @Column(name = "day_left")
    private LocalDate dayLeft;

    @Column(name = "due_total", nullable = false)
    private String dueTotal;

    protected PersonSnapshot() {
    }

    public PersonSnapshot(LocalDate dayLeft, String dueTotal) {
        this.dayLeft = dayLeft;
        this.dueTotal = dueTotal;
    }

    /** The line shown on the person's row: "<the day being left> <due-total>". */
    public String line() {
        return (dayLeft == null ? "" : dayLeft.toString()) + " " + dueTotal;
    }
}
