package net.officefloor.hq.app.holiday;

/** Body of an add of a holiday: the signed-in user and the date (yyyy-mm-dd). */
public record HolidayRequest(String user, String date) {
}
