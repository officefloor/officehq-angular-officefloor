package net.officefloor.hq.app.rate;

/** The body of a set of a rate: the grade, the percent, the optional from-date and to-date (yyyy-mm-dd) and who
 *  makes the change. */
public record RateRequest(String grade, String rate, String from, String to, String user) {
}
