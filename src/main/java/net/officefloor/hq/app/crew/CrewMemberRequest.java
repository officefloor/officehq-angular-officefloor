package net.officefloor.hq.app.crew;

/** Request body to add a member to a crew: who is acting, the crew and the person's id. */
public record CrewMemberRequest(String user, String crew, String personId) {
}
