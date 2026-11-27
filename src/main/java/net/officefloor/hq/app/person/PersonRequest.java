package net.officefloor.hq.app.person;

/**
 * Who adds or edits a person, and the person's name and grade (A, B or C). An edit carries the
 * version of the person it was made from.
 */
public record PersonRequest(String by, String name, String grade, Long version) {
}
