package net.officefloor.hq.app.person;

/**
 * The body of an add or an edit of a person. On an edit, {@code version} is the version of the
 * person the form loaded; the edit is refused when the person has been saved since.
 */
public record PersonRequest(String name, String grade, Long version) {
}
