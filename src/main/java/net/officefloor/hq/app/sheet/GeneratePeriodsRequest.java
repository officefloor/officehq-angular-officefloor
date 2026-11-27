package net.officefloor.hq.app.sheet;

/** The body of generating monthly periods: a from and to date (yyyy-mm-dd; blank is the sheet's today). */
public record GeneratePeriodsRequest(String from, String to) {
}
