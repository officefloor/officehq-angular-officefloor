package net.officefloor.hq.app.note;

/** A note of the sheet: the sheet's today when it was added, who added it, and its text. */
public record NoteResponse(long id, String addedOn, String addedBy, String text) {
}
