package net.officefloor.hq.app.sheet;

/** Body of an add or edit of a person: the name and the grade (A, B or C). */
public record PersonRequest(String name, String grade) {
}
