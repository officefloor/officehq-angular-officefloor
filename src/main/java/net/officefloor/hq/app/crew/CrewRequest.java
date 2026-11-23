package net.officefloor.hq.app.crew;

/** Body of adding a crew: its name and the id of its lead. */
public record CrewRequest(String name, Long leadId) {
}
