package net.officefloor.hq.app.crew;

/** A crew that has been read and checked: the name trimmed and not blank, and the lead's person id. */
public record ValidCrew(String name, long leadId) {
}
