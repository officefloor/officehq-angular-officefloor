package net.officefloor.hq.app.settings;

/** A delegation request that passed the form checks; a blank date is null. */
public record ValidDelegation(String user, String name, String from, String to) {
}
