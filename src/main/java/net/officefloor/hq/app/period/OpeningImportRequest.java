package net.officefloor.hq.app.period;

/** The body of an opening-balance paste: lines of name,period,amount and who makes the change. */
public record OpeningImportRequest(String text, String user) {
}
