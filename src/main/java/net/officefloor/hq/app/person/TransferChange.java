package net.officefloor.hq.app.person;

/** A validated request to transfer a person to another sheet. */
public record TransferChange(String sheetId, String user, String toSheetId) {
}
