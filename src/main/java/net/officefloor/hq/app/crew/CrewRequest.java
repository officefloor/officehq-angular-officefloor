package net.officefloor.hq.app.crew;

/** A crew to add to the sheet: its name and its lead (a person's id). */
public record CrewRequest(String name, String leadId) {
}
