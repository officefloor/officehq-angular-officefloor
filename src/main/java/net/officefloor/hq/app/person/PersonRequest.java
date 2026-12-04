package net.officefloor.hq.app.person;

/** The body of an add or an edit of a person. */
public record PersonRequest(String name, String grade) {
}
