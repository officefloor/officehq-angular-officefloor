package net.officefloor.hq.app.person;

/** Body of an add or edit of a person: a name and a grade (A, B or C). */
public record PersonRequest(String name, String grade) {
}
