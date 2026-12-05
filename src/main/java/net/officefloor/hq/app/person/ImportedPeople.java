package net.officefloor.hq.app.person;

import java.util.List;

/** Every line of an import of people, checked, in the order pasted. */
public record ImportedPeople(List<PersonRequest> people) {
}
