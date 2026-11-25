package net.officefloor.hq.app.person;

import java.util.List;

/** The result of a bulk hold: how many people were held, and those people as they now stand. */
public record BulkHeld(int held, List<Person> people) {
}
