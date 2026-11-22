package net.officefloor.hq.app.crew;

/** A validated crew (name trimmed) with its lead to add to a sheet by a user. */
public record CrewChange(String sheetId, String user, String name, long leadId, String leadName) {
}
