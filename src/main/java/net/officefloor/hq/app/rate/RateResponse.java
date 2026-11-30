package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen shows it: a percent with two decimals, e.g. "12.50", and the date it
 * applies from (yyyy-mm-dd), or null when it applies from the beginning of time; and the date it applies through, or null when it has no end.
 */
public record RateResponse(String grade, String rate, String from, String to) {
}
