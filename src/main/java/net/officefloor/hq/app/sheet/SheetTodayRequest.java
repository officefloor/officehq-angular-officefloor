package net.officefloor.hq.app.sheet;

/** Request body to change a sheet's today: who is changing it and the new date (yyyy-MM-dd). */
public record SheetTodayRequest(String user, String today) {
}
