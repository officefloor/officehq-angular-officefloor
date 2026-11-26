package net.officefloor.hq.app.sheet;

/** Body of adding a crew: its name and the id of its lead (a person of the sheet). */
public record CrewRequest(String name, Long leadId) {
}
