package net.officefloor.hq.app.sheet;

/** The body of an add or edit of a person: a name (required) and a grade (A, B or C). */
public record PersonRequest(String name, String grade) {
}
