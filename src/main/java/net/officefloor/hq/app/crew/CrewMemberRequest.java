package net.officefloor.hq.app.crew;

/** Body of an add of a crew member: the signed-in user and the person's id. */
public record CrewMemberRequest(String user, Long personId) {
}
