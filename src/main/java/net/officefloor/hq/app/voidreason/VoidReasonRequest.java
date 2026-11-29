package net.officefloor.hq.app.voidreason;

/** Body of an add of a void reason: the signed-in user and the reason's text. */
public record VoidReasonRequest(String user, String reason) {
}
