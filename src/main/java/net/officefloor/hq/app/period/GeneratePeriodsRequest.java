package net.officefloor.hq.app.period;

/** The body of generating monthly periods: a from-date and a to-date (yyyy-mm-dd; blank: the sheet's today). */
public record GeneratePeriodsRequest(String from, String to) {
}
