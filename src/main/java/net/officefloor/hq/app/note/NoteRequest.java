package net.officefloor.hq.app.note;

/** Add a note: its text, by the signed-in user. */
public record NoteRequest(String text, String user) {
}
