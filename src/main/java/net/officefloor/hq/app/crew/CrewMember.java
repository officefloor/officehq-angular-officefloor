package net.officefloor.hq.app.crew;

/** A person in a crew (its lead or a member): their id and name. */
public record CrewMember(long personId, String name) {
}
