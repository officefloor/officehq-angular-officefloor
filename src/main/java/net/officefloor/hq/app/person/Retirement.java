package net.officefloor.hq.app.person;

/** A past retirement of a person: retired from {@code from} and unretired on {@code to}
 *  (both yyyy-mm-dd). A claim dated after the from and before the to is refused. */
public record Retirement(String from, String to) implements java.io.Serializable {

    /** True when {@code date} falls strictly after the from and before the to. */
    public boolean within(java.time.LocalDate date) {
        return date.isAfter(java.time.LocalDate.parse(from)) && date.isBefore(java.time.LocalDate.parse(to));
    }
}
