package net.officefloor.hq.app.crew;

/** A crew member that has been read and checked: the crew's name and the person's id. */
public record ValidCrewMember(String crew, long personId) {
}
