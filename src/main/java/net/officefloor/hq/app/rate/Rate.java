package net.officefloor.hq.app.rate;

/** A grade's rate on a sheet, as the screen shows it: the grade and the percent (two decimals). */
public record Rate(String grade, String rate) {

    /** Hundredths of a percent as a percent with two decimals. */
    static String percent(long bp) {
        return String.format("%d.%02d", bp / 100, bp % 100);
    }
}
