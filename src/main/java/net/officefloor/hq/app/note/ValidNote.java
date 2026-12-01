package net.officefloor.hq.app.note;

/** A note to add that passed validation: its text trimmed and not blank. */
public record ValidNote(String user, String text) {
}
