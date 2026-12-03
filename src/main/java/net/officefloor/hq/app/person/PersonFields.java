package net.officefloor.hq.app.person;

/**
 * A person's fields once validated: a non-blank name and a grade of A, B or C, and for an edit the
 * version the editor loaded (null when not given).
 */
public record PersonFields(String name, String grade, Long version) {
}
