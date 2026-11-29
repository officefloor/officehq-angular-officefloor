package net.officefloor.hq.app.person;

/** A checked patron to name: the sheet, the signed-in user and the patron's id. */
public record ValidPatron(String sheetId, String user, long patronId) {
}
