package net.officefloor.hq.app.sheet;

/** Who changes the sheet's today, and to what (yyyy-mm-dd). */
public record SetTodayRequest(String by, String today) {
}
