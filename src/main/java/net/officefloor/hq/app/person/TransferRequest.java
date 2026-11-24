package net.officefloor.hq.app.person;

/** The body of transferring a person to another sheet: the other sheet's id and who makes the change. */
public record TransferRequest(String to, String user) {
}
