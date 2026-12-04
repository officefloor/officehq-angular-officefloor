package net.officefloor.hq.app.person;

import java.util.List;

/** An import done: how many people were added, and those people in the order of their lines. */
public record ImportResult(int added, List<Person> people) {
}
