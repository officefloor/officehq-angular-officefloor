package net.officefloor.hq.app.person;

/** A checked hold or release of a person: the sheet and the signed-in user. */
public record ValidHold(String sheetId, String user) {
}
