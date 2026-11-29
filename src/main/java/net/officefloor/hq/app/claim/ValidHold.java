package net.officefloor.hq.app.claim;

/** A checked hold or release of a claim: on a loaded sheet, by a signed-in user. */
public record ValidHold(String sheetId, String user) {
}
