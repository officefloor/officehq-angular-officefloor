package net.officefloor.hq.app.person;

/**
 * Body of an add or edit of a person: a name and a grade (A, B or C). An edit carries the version
 * of the person the editor loaded; it is refused when the person has been saved since.
 */
public record PersonRequest(String name, String grade, Long version) {
}
