package net.officefloor.hq.app.person;

import java.util.List;

/**
 * An import done: how many people were added and how many (matched by name or alias) were updated,
 * and those people as stored now in the order of their lines.
 */
public record ImportResult(int added, int updated, List<Person> people) {
}
