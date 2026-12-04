package net.officefloor.hq.app.person;

import java.util.List;

/** The answer to a bulk retire: how many people were retired, and those people as stored now. */
public record BulkRetireResult(int retired, List<Person> people) {
}
