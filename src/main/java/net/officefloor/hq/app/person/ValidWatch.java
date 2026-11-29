package net.officefloor.hq.app.person;

/** A checked watch toggle of a person by the user. */
public record ValidWatch(String sheetId, String user, boolean on) {
}
