package net.officefloor.hq.app.claim;

/** A checked move of a claim to another person on the sheet. */
public record ValidReassign(String sheetId, String user, long toPersonId) {
}
