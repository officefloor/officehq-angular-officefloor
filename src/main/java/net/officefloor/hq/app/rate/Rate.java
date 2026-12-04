package net.officefloor.hq.app.rate;

/**
 * A grade's rate on a sheet as the screen sees it: a percent with two decimals and the date it
 * applies from (yyyy-mm-dd), null when it applies from the beginning of time, and the
 * date it applies through, null when open-ended; inherited when it is not the sheet's own but
 * comes from its parent sheets (in force only where the sheet has none of its own); version is how
 * many versions the rate has (its newest is the one in force).
 *
 * <p>A rate saved forward-only applies only to claims added after it was saved, so a claim may see other rates
 * than the ones in force. The claims that see an entry are those whose added sequence (a claim's addedSeq) is
 * above visibleAfter (null: every claim) and at most hiddenFrom (null: no limit). The rates in force — shown on
 * the rates panel, used for the preview and the calendar — are the entries with no hiddenFrom.
 */
public record Rate(String grade, String rate, String from, String to, boolean inherited, int version,
        Long visibleAfter, Long hiddenFrom) {

    public Rate(String grade, String rate, String from, String to, boolean inherited, int version) {
        this(grade, rate, from, to, inherited, version, null, null);
    }

    /** Whether a claim of the added sequence sees this entry. */
    public boolean seenBy(long addedSeq) {
        return (visibleAfter == null || addedSeq > visibleAfter) && (hiddenFrom == null || addedSeq <= hiddenFrom);
    }

    /** Whether this entry is one of the rates in force (not one only older claims still see). */
    public boolean inForce() {
        return hiddenFrom == null;
    }

    /** This entry seen by the claims in a window. */
    Rate within(Long after, Long through) {
        return new Rate(grade, rate, from, to, inherited, version, after, through);
    }

    public Rate(String grade, String rate, String from, String to, boolean inherited) {
        this(grade, rate, from, to, inherited, 1);
    }

    public Rate(String grade, String rate, String from, String to) {
        this(grade, rate, from, to, false, 1);
    }
}
