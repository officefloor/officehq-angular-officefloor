package net.officefloor.hq.app.person;

/** Body of transferring a person to another sheet: the other sheet's id. */
public record TransferRequest(String toSheet) {
}
