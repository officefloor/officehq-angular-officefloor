package net.officefloor.hq.app.person;

/** The body of naming a patron: the id of the person named and who makes the change. */
public record PatronRequest(Long patronId, String user) {
}
