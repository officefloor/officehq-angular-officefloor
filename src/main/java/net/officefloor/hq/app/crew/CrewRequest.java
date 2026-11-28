package net.officefloor.hq.app.crew;

/** Who adds a crew, its name and its lead (a person on the sheet). */
public record CrewRequest(String by, String name, Long leadId) {
}
