package net.officefloor.hq.app.rate;

/** The body of a withdrawal of a rate: the grade, the from-date (yyyy-mm-dd; blank for a rate that
 *  applies from the start) and who makes the change. */
public record RateWithdrawRequest(String grade, String from, String user) {
}
