package net.officefloor.hq.app.settings;

/** Body of delegating the steward role: the user and the from- and to-dates (yyyy-mm-dd; blank: the sheet's today). */
public record DelegationRequest(String user, String from, String to) {
}
