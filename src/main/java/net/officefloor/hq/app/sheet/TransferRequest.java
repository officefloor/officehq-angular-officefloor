package net.officefloor.hq.app.sheet;

/** The body of a transfer of a person to another sheet: the id of the sheet they go to. */
public record TransferRequest(String to) {
}
