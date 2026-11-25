package net.officefloor.hq.app.crew;

/** Add a crew: its name and its lead's person id, by the signed-in user. */
public record CrewRequest(String name, Long leadId, String user) {
}
