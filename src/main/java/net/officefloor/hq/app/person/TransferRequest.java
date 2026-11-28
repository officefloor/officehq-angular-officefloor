package net.officefloor.hq.app.person;

/** Who transfers a person, and the id of the sheet they go to. */
public record TransferRequest(String by, String to) {
}
