package net.officefloor.hq.app.person;

/** A checked undo of a merge: by a steward, on the sheet. */
public record ValidMergeUndo(String sheetId, String user) {
}
