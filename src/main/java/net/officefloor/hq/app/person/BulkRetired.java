package net.officefloor.hq.app.person;

import java.util.List;

/** The result of a bulk retire: how many people were retired, and those people as stored now. */
public record BulkRetired(int retired, List<PersonResponse> people) {
}
