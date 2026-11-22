package net.officefloor.hq.app.person;

/** Request body to undo the transfer that brought a person to a sheet: who is acting. */
public record TransferUndoRequest(String user) {
}
