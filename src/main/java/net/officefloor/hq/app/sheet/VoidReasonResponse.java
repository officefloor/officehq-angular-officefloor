package net.officefloor.hq.app.sheet;

/** A void reason on the sheet's list and how many VOID claims were voided with it. */
public record VoidReasonResponse(String reason, int count) {
}
