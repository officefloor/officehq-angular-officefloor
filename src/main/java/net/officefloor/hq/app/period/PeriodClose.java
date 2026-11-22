package net.officefloor.hq.app.period;

/** A validated request to close the named period on a sheet. */
public record PeriodClose(String sheetId, String user, String name) {
}
