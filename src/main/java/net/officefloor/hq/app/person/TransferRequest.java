package net.officefloor.hq.app.person;

/** The body of transferring a person: the id of the sheet they move to. */
public record TransferRequest(String toSheetId) {
}
