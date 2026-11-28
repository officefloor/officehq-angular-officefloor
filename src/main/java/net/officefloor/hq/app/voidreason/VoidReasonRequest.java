package net.officefloor.hq.app.voidreason;

/** Who adds a void reason, and its text. */
public record VoidReasonRequest(String by, String reason) {
}
