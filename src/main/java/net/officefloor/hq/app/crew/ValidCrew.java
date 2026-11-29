package net.officefloor.hq.app.crew;

/** A checked add of a crew: who adds it, the sheet, the name (trimmed) and the lead. */
public record ValidCrew(String user, String sheetId, String name, long leadId, String leadName) {
}
