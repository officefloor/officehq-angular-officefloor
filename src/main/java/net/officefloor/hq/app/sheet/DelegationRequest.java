package net.officefloor.hq.app.sheet;

/** The body of delegating the steward role: the user and the from and to date (yyyy-mm-dd, inclusive; a blank from-date is the sheet's today). */
public record DelegationRequest(String user, String from, String to) {
}
