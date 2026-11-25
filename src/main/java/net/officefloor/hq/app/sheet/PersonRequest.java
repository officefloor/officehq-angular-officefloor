package net.officefloor.hq.app.sheet;

/**
 * Body of an add or edit of a person: the name and the grade (A, B or C). On an edit, {@code version} is the
 * version of the person the editor loaded (null: not checked); the edit is refused when it has moved on.
 */
public record PersonRequest(String name, String grade, Integer version) {
}
