package net.officefloor.hq.app.person;

import java.util.List;

/** The outcome of an import of people: the people added and the people updated, each in line order. */
public record ImportResult(List<Person> added, List<Person> updated) {
}
