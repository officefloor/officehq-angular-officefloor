package net.officefloor.hq.app.person;

/** The body of an add or edit of a person: the name, the grade and who makes the change. */
public record PersonRequest(String name, String grade, String user) {
}
