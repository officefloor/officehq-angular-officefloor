package net.officefloor.hq.app.person;

import java.util.List;

/** How many people an import added and how many it updated, and those people in the order of the lines. */
public record ImportedPeople(int added, int updated, List<PersonResponse> people) {
}
