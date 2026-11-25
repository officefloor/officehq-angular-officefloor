package net.officefloor.hq.app.sheet;

/**
 * A grade's rate on a sheet, as sent to the screen: a percent with two decimals, and the date it applies
 * from (yyyy-MM-dd), or null when it applies from the beginning of time.
 */
public record Rate(String grade, String rate, String from) {
}
