package net.officefloor.hq.app.note;

/** A checked add of a note: who adds it, the sheet and the text (trimmed, single spaced). */
public record ValidNote(String user, String sheetId, String text) {
}
