package net.officefloor.hq.app.person;

/** Who undoes the transfer that brought a person here. */
public record TransferUndoRequest(String by) {
}
