package net.officefloor.hq.app.person;

import java.util.List;

/** The people an import added and the people it updated (as the screen sees them), each in the order pasted. */
public record ImportedPeople(List<Person> people, List<PersonResponse> updated) {
}
