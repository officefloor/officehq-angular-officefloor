package net.officefloor.hq.app.setting;

/** A delegation of the steward role: to a user, by a steward, from a date to a date (yyyy-mm-dd), inclusive. */
public record DelegationResponse(long id, String user, String by, String from, String to) {
}
