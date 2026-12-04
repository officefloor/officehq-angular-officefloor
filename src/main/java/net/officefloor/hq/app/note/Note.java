package net.officefloor.hq.app.note;

/** A note on a sheet: the sheet's today when it was added, who added it, and its text. */
public record Note(long seq, String on, String by, String text) {
}
