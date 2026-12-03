package net.officefloor.hq.app.rate;

/**
 * A grade's rate on a sheet as the screen sees it: a percent with two decimals and the date it
 * applies from (yyyy-mm-dd), null when it applies from the beginning of time, and the
 * date it applies through, null when open-ended; inherited when it is not the sheet's own but
 * comes from its parent sheets (in force only where the sheet has none of its own).
 */
public record Rate(String grade, String rate, String from, String to, boolean inherited) {

    public Rate(String grade, String rate, String from, String to) {
        this(grade, rate, from, to, false);
    }
}
