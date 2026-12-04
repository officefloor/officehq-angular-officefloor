package net.officefloor.hq.app.person;

/** A past retirement of a person: retired from a date, unretired on a later date (yyyy-mm-dd). */
public record RetirementSpan(String from, String to) {

    /** Whether a claim dated on the date (yyyy-mm-dd) falls after the from and before the to. */
    public boolean excludes(String date) {
        return from.compareTo(date) < 0 && to.compareTo(date) > 0;
    }
}
