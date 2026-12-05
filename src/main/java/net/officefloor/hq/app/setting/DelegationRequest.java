package net.officefloor.hq.app.setting;

/** The body of delegating the steward role: the user, and the from- and to-date (yyyy-mm-dd; blank: the sheet's today). */
public record DelegationRequest(String user, String from, String to) {
}
