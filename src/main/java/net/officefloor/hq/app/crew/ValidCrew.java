package net.officefloor.hq.app.crew;

/** A crew to add that passed validation: its name trimmed and not blank, and its lead's id. */
public record ValidCrew(String user, String name, long leadId) {
}
