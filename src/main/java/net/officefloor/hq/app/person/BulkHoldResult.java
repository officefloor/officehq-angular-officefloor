package net.officefloor.hq.app.person;

import java.util.List;

/** The answer to a bulk hold: how many people were held, and those people as stored now. */
public record BulkHoldResult(int held, List<Person> people) {
}
