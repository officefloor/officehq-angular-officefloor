package net.officefloor.hq.app.setting;

/** Request body to add a holiday: who is acting and the date (yyyy-mm-dd). */
public record HolidayRequest(String user, String date) {
}
