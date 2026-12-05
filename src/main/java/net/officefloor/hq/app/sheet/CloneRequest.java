package net.officefloor.hq.app.sheet;

/** The body of a clone of the sheet: the id of the sheet to clone it to. */
public record CloneRequest(String toSheetId) {
}
