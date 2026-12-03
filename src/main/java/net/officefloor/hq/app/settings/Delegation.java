package net.officefloor.hq.app.settings;

/** A steward's delegation of the steward role to a user, from a from-date to a to-date (yyyy-mm-dd, inclusive). */
public record Delegation(String steward, String user, String from, String to) {
}
