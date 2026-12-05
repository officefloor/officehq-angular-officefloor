package net.officefloor.hq.app.person;

/** A transfer request once read: the id of the sheet the person moves to (trimmed, never blank). */
public record ValidTransfer(String toSheetId) {
}
