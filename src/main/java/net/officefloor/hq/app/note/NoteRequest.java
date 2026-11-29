package net.officefloor.hq.app.note;

/** Body of an add of a note: the signed-in user and the note's text. */
public record NoteRequest(String user, String text) {
}
