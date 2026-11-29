package net.officefloor.hq.app.person;

/** Body of a transfer of a person to another sheet: the signed-in user and the id of the sheet transferred to. */
public record TransferRequest(String user, String toSheet) {
}
