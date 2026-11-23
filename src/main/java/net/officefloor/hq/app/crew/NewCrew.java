package net.officefloor.hq.app.crew;

/** A crew being added: its name (trimmed) and the id of its lead. */
public record NewCrew(String name, Long leadId) {
}
