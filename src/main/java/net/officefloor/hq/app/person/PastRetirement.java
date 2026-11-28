package net.officefloor.hq.app.person;

/** A past retirement of a person: from the date they were retired from to the day they were unretired (yyyy-mm-dd). */
public record PastRetirement(String from, String to) {

    /** Whether a claim dated on a date (yyyy-mm-dd) is refused by it: after the from and before the to. */
    public boolean refuses(String date) {
        return date != null && date.compareTo(from) > 0 && date.compareTo(to) < 0;
    }
}
