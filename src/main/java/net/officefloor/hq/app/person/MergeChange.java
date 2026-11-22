package net.officefloor.hq.app.person;

/** A validated request to merge a person into another. */
public record MergeChange(String sheetId, String user, String intoId) {
}
