package net.officefloor.hq.app.person;

/** The body of an add or edit of a person: the name, the grade and who makes the change; an edit
 *  also carries the version of the person its editor loaded. */
public record PersonRequest(String name, String grade, String user, Long version) {
}
