package net.officefloor.hq.app.person;

/** A validated request to undo the transfer that brought a person to a sheet. */
public record TransferUndoChange(String sheetId, String user) {
}
