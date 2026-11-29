package net.officefloor.hq.app.note;

/** A note as the screen sees it: its id, the sheet's today when added, who added it and its text. */
public record NoteResponse(long id, String addedOn, String user, String text) {
}
