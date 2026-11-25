package net.officefloor.hq.app.rate;

/** A grade's rate on a sheet, as the screen shows it: the grade, the percent (two decimals) and the
 *  date it applies from (yyyy-mm-dd; null when it applies from the beginning of time)
 *  and the date it applies through (null when it is open-ended), and how many versions it has
 *  (the one in force being the newest). */
public record Rate(String grade, String rate, String from, String to, int version) implements java.io.Serializable {

    /** Hundredths of a percent as a percent with two decimals. */
    static String percent(long bp) {
        return String.format("%d.%02d", bp / 100, bp % 100);
    }
}
