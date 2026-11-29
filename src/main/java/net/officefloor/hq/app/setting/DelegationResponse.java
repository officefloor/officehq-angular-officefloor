package net.officefloor.hq.app.setting;

/** A delegation of the steward role as stored: the user, the inclusive range (yyyy-mm-dd) and the steward who delegated. */
public record DelegationResponse(long id, String user, String from, String to, String by) {
}
