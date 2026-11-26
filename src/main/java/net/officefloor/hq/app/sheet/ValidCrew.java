package net.officefloor.hq.app.sheet;

/** A validated crew: its name (trimmed, not blank, at most 200 characters) and its lead's person id. */
public record ValidCrew(String name, long leadId) {
}
