package net.officefloor.hq.app.person;

/** A checked merge: by a steward, into the person with the id. */
public record ValidMerge(String sheetId, String user, long intoId) {
}
