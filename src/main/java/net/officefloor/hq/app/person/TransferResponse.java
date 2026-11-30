package net.officefloor.hq.app.person;

/** The outcome of a transfer: the person's name, the sheet they left and the sheet they now belong to. */
public record TransferResponse(String name, String fromSheet, String toSheet) {
}
