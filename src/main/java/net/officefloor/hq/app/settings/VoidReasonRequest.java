package net.officefloor.hq.app.settings;

/** Add a void reason: its text, by the signed-in user. */
public record VoidReasonRequest(String reason, String user) {
}
