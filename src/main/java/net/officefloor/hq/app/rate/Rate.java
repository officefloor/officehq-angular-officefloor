package net.officefloor.hq.app.rate;

/** A grade's rate on a sheet: a percent with two decimals, kept in hundredths of a percent. */
public record Rate(String sheetId, String grade, long basisPoints) {

    /** The percent with two decimals, e.g. "12.50". */
    public String pct() {
        return (basisPoints / 100) + "." + String.format("%02d", basisPoints % 100);
    }
}
