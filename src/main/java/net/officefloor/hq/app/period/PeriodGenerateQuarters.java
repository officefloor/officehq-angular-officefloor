package net.officefloor.hq.app.period;

/** A validated request to generate the four calendar quarters of a year. */
public record PeriodGenerateQuarters(String sheetId, String user, int year) {
}
