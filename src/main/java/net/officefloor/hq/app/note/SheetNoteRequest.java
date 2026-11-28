package net.officefloor.hq.app.note;

/** Who adds a sheet note, and its text. */
public record SheetNoteRequest(String by, String text) {
}
