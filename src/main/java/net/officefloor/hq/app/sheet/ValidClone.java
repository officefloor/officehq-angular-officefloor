package net.officefloor.hq.app.sheet;

/** A clone asked for: the id (trimmed, not blank) of the sheet to clone to. */
public record ValidClone(String toSheetId) {
}
