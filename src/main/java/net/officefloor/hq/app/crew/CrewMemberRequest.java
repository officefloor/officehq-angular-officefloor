package net.officefloor.hq.app.crew;

/** Add a member to a crew: the person's id, by the signed-in user. */
public record CrewMemberRequest(Long personId, String user) {
}
