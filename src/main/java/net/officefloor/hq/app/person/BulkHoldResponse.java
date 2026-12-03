package net.officefloor.hq.app.person;

import java.util.List;

/** How many people a bulk hold held, and those people as now stored, in list order. */
public record BulkHoldResponse(int held, List<PersonResponse> people) {
}
