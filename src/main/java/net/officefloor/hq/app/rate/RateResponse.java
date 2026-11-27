package net.officefloor.hq.app.rate;

/** A grade's rate as the screen reads it: the percent with two decimals, e.g. "12.50". */
public record RateResponse(String grade, String pct) {
}
