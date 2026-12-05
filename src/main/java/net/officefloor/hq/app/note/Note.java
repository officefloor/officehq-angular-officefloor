package net.officefloor.hq.app.note;

/** A note on a sheet: the sheet's today when it was added (yyyy-MM-dd), who added it, and its text. */
public record Note(String sheetId, String addedOn, String addedBy, String text) {
}
