package net.officefloor.hq.app.sheet;

/** The body of adding a crew to the sheet: its name and its lead (a person's id). */
public record CrewRequest(String name, Long leadId) {
}
