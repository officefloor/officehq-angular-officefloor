package net.officefloor.hq.app.crew;

/** Who adds a member to a crew, and the member (a person on the sheet). */
public record CrewMemberRequest(String by, Long personId) {
}
