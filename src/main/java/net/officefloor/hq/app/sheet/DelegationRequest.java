package net.officefloor.hq.app.sheet;

/** Body of delegating the steward role: the user name, and the from- and to-dates (yyyy-MM-dd; blank from: today). */
public record DelegationRequest(String user, String from, String to) {
}
