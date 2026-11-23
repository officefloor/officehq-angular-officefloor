package net.officefloor.hq.app.person;

/** A validated request to undo the last merge into a person. */
public record MergeUndoChange(String sheetId, String user) {
}
