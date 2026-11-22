package net.officefloor.hq.app.crew;

/** A validated member (person id and name) to add to a sheet's crew by a user. */
public record CrewMemberChange(String sheetId, String user, String crew, long personId, String personName) {
}
