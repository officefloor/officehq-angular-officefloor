package net.officefloor.hq.app.note;

/** A sheet note: the sheet's today when it was added (yyyy-mm-dd), who added it, and its text. */
public record SheetNote(long id, String date, String by, String text) {
}
