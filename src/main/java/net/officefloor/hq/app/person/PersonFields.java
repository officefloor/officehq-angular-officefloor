package net.officefloor.hq.app.person;

/** A person's fields once validated: a non-blank name and a grade of A, B or C. */
public record PersonFields(String name, String grade) {
}
