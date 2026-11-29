package net.officefloor.hq.app.voidreason;

/** A void reason as the screen sees it, with the count of VOID claims voided with it. */
public record VoidReasonResponse(String reason, int count) {
}
