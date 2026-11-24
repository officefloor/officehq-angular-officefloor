package net.officefloor.hq.app.settings;

/** Add a holiday: its date (yyyy-mm-dd), by the signed-in user. */
public record HolidayRequest(String date, String user) {
}
