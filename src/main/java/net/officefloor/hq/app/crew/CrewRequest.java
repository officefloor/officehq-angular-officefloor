package net.officefloor.hq.app.crew;

/** Body of adding a crew: its name and the lead's person id. */
public record CrewRequest(String name, Long leadId) {
}
