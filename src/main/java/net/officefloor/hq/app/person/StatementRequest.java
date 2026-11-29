package net.officefloor.hq.app.person;

/** Body of a statement of a person: the signed-in user and the date it is taken as of (blank: now). */
public record StatementRequest(String user, String asOf) {
}
