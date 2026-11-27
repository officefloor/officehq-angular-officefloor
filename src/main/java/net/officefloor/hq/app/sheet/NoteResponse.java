package net.officefloor.hq.app.sheet;

/** A note on the sheet: the sheet's today when it was added, the user who added it and its text. */
public record NoteResponse(String date, String user, String text) {
}
