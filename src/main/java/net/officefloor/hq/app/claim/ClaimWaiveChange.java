package net.officefloor.hq.app.claim;

/** A validated waiver of a claim's late charge, by a steward. */
public record ClaimWaiveChange(String sheetId, String user) {
}
