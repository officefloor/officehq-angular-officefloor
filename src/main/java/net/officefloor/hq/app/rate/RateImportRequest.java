package net.officefloor.hq.app.rate;

/** The body of a rate import: lines of grade,rate,from,to and who makes the change. */
public record RateImportRequest(String text, String user) {
}
