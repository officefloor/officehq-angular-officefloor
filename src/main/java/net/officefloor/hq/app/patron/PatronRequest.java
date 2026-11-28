package net.officefloor.hq.app.patron;

/** Who names a patron for a person, and the patron (a person on the same sheet). */
public record PatronRequest(String by, Long patronId) {
}
