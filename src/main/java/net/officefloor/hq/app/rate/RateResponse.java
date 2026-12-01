package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen shows it: a percent with two decimals, e.g. "12.50", and the date it
 * applies from (yyyy-mm-dd), or null when it applies from the beginning of time; and the date it applies through, or null when it has no end; and how many levels up the sheet's parents it comes from
 * (null or 0: the sheet's own; 1: its parent's; up to 3); and how many versions it has been kept as (the newest is in force);
 * and, for a forward-only rate, the claim-added mark it was saved at (it applies only to claims whose added is greater;
 * null: to every claim); and, for an older version replaced by a forward-only one, the mark it is kept through
 * (it still applies to claims whose added is at most that; null for the version in force).
 */
public record RateResponse(String grade, String rate, String from, String to, Integer level, Integer version,
        Long after, Long through) {

    public RateResponse(String grade, String rate, String from, String to, Integer level) {
        this(grade, rate, from, to, level, null, null, null);
    }

    public RateResponse(String grade, String rate, String from, String to, Integer level, Integer version) {
        this(grade, rate, from, to, level, version, null, null);
    }

    /** How many levels up the parents it comes from; 0 for the sheet's own. */
    public int depth() {
        return level == null ? 0 : level;
    }

    /** The same rate as one from the given number of levels up. */
    public RateResponse at(int depth) {
        return new RateResponse(grade, rate, from, to, depth, version, after, through);
    }

    /** Whether it is an older version kept only for the claims added before a forward-only replacement. */
    public boolean kept() {
        return through != null;
    }

    /** Whether it applies to a claim with the given added mark (null: any claim, taking only the versions in force). */
    public boolean appliesTo(Long added) {
        if (added == null) {
            return through == null;
        }
        return (after == null || added > after) && (through == null || added <= through);
    }
}
