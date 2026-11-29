package net.officefloor.hq.app.crew;

/** A checked add of a crew member: who adds it, the sheet, the crew and the person. */
public record ValidCrewMember(String user, String sheetId, long crewId, String crewName, long personId,
        String personName) {
}
