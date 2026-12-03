package net.officefloor.hq.app.voidreason;

/** A void reason on a sheet's list, with the count of VOID claims voided with it. */
public record VoidReason(String reason, int count) {
}
