package net.officefloor.hq.app.settings;

/** A delegation of the steward role: the user acting as a steward, the steward who delegated, and the from- and to-date (yyyy-mm-dd, inclusive). */
public record DelegationResponse(String user, String by, String from, String to) {
}
