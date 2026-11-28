package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen reads it: the percent with two decimals, e.g. "12.50", and its
 * from-date (yyyy-mm-dd), or null when it applies from the beginning of time, and its to-date (inclusive), or null when open-ended.
 */
public record RateResponse(String grade, String pct, String from, String to) {
}
