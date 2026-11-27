package net.officefloor.hq.app.sheet;

/** A grade's rate in force on the first day of a month (yyyy-mm): a percent with two decimals (null = none). */
public record RateMonthResponse(String grade, String month, String rate) {
}
