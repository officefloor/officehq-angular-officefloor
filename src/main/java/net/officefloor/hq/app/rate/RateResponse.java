package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen shows it: a percent with two decimals, e.g. "12.50", and the date it
 * applies from (yyyy-mm-dd), or null when it applies from the beginning of time; and the date it applies through, or null when it has no end; and how many levels up the sheet's parents it comes from
 * (null or 0: the sheet's own; 1: its parent's; up to 3); and how many versions it has been kept as (the newest is in force).
 */
public record RateResponse(String grade, String rate, String from, String to, Integer level, Integer version) {

    public RateResponse(String grade, String rate, String from, String to, Integer level) {
        this(grade, rate, from, to, level, null);
    }

    /** How many levels up the parents it comes from; 0 for the sheet's own. */
    public int depth() {
        return level == null ? 0 : level;
    }

    /** The same rate as one from the given number of levels up. */
    public RateResponse at(int depth) {
        return new RateResponse(grade, rate, from, to, depth, version);
    }
}
