package net.officefloor.hq.app.person;

import java.util.List;

/** How many people an import added, and those people in the order they were added. */
public record ImportedPeople(int added, List<PersonResponse> people) {
}
