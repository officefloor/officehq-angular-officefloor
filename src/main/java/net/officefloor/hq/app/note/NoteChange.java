package net.officefloor.hq.app.note;

/** A validated note (trimmed) to add to a sheet by a user. */
public record NoteChange(String sheetId, String user, String text) {
}
