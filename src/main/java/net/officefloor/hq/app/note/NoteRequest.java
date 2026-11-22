package net.officefloor.hq.app.note;

/** Request body to add a note: who is acting and the note's text. */
public record NoteRequest(String user, String text) {
}
