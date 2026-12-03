package net.officefloor.hq.app.rate;

/**
 * A grade's rate on a sheet as the screen sees it: a percent with two decimals and the date it
 * applies from (yyyy-mm-dd), null when it applies from the beginning of time.
 */
public record Rate(String grade, String rate, String from) {
}
