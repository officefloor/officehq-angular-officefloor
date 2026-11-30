package net.officefloor.hq.app.person;

/** A person as the screen shows it, with the version an edit of it must name. */
public record PersonResponse(long id, String name, String grade, long version) {
}
