package net.officefloor.hq.app.note;

/** A note on a sheet: the sheet's today when it was added (yyyy-mm-dd), who added it and its text. */
public record Note(long id, String date, String user, String text) {
}
