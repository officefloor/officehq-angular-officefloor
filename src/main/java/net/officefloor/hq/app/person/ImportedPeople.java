package net.officefloor.hq.app.person;

import java.util.List;

/**
 * Every line of an import of people, checked, in the order pasted: each with the person on the sheet it names
 * (by name or alias) and so updates, or null when it adds a new person.
 */
public record ImportedPeople(List<Line> lines) {

    /** One checked line: the person it updates (null: it adds one) and what it gives. */
    public record Line(Person existing, PersonRequest person) {
    }
}
