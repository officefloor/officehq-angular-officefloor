package net.officefloor.hq.app.crew;

/** A crew member to add that passed validation: the crew's name and the person's id. */
public record ValidCrewMember(String user, String crew, long personId) {
}
