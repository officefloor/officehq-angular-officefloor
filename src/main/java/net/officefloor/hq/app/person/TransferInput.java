package net.officefloor.hq.app.person;

/** A transfer's checked request: the (trimmed) id of the sheet to transfer to. */
public record TransferInput(String toSheet) {
}
