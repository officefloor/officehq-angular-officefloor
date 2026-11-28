package net.officefloor.hq.app.holiday;

/** Who adds a holiday, and its date (yyyy-mm-dd). */
public record HolidayRequest(String by, String date) {
}
