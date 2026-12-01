package net.officefloor.hq.app.person;

/** A retirement that has ended: retired from a date (yyyy-mm-dd) and unretired on a later one. */
public record PastRetirement(String from, String to) {

    /** Whether a claim dated so (yyyy-mm-dd) falls inside this retirement: after its from and before its to. */
    public boolean excludes(String date) {
        return date.compareTo(from) > 0 && date.compareTo(to) < 0;
    }
}
