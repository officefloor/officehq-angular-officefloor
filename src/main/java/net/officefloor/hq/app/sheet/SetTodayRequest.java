package net.officefloor.hq.app.sheet;

/** Body of a change to the sheet's today: the signed-in user and the new date (yyyy-mm-dd). */
public record SetTodayRequest(String user, String today) {
}
