package net.officefloor.hq.app.crew;

/** A member to add to a crew (by name): a person on the sheet (by id). */
public record CrewMemberRequest(String crew, String personId) {
}
