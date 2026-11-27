package net.officefloor.hq.app.sheet;

/** The body of withdrawing a rate: the grade and its from-date (yyyy-mm-dd; blank = the rate from the start). */
public record RateWithdrawRequest(String grade, String from) {
}
