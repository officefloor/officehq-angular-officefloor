package net.officefloor.hq.app.sheet;

/** A note on a sheet: the sheet's today when it was added (yyyy-MM-dd), the user who added it, and its text. */
public record SheetNote(String date, String user, String text) {
}
