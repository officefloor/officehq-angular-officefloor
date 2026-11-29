package net.officefloor.hq.app.person;

/** A checked transfer: by a steward of the sheet, to the other sheet with the id. */
public record ValidTransfer(String sheetId, String user, String toSheetId) {
}
