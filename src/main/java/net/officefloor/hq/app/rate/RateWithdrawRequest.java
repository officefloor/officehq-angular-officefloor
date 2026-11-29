package net.officefloor.hq.app.rate;

/** Who withdraws a rate, its grade and its from-date (yyyy-mm-dd; blank or null for the rate from the beginning of time). */
public record RateWithdrawRequest(String by, String grade, String from) {
}
