package net.officefloor.hq.app.crew;

/** Body of an add of a crew: the signed-in user, the crew's name and its lead (a person's id). */
public record CrewRequest(String user, String name, Long leadId) {
}
