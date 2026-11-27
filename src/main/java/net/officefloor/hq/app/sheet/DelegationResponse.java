package net.officefloor.hq.app.sheet;

/** A delegation of the steward role: the user acts as a steward for the steward from the from-date to the to-date (inclusive). */
public record DelegationResponse(String user, String steward, String from, String to) {
}
