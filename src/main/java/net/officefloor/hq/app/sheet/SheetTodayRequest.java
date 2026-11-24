package net.officefloor.hq.app.sheet;

/** The body of a change to a sheet's today: the new date (ISO yyyy-MM-dd) and who changes it. */
public record SheetTodayRequest(String date, String user) {
}
