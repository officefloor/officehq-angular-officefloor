package net.officefloor.hq.app.person;

/** Body of naming a patron: the signed-in user and the id of the person to name. */
public record PatronRequest(String user, Long patronId) {
}
