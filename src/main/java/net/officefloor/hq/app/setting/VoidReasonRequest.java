package net.officefloor.hq.app.setting;

/** Request body to add a void reason: who is acting and the reason's text. */
public record VoidReasonRequest(String user, String reason) {
}
