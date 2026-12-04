package net.officefloor.hq.app.person;

/** Body of transferring a person to another sheet: the id of the sheet they go to. */
public record TransferRequest(String toSheet) {
}
