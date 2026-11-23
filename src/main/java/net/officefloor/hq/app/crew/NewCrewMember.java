package net.officefloor.hq.app.crew;

/** A member being added to a crew: the crew's name and the person's id. */
public record NewCrewMember(String crew, Long personId) {
}
