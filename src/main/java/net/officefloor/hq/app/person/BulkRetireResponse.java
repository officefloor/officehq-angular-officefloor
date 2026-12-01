package net.officefloor.hq.app.person;

import java.util.List;

/** How many people a bulk retire retired, and those people as now stored, in list order. */
public record BulkRetireResponse(int retired, List<PersonResponse> people) {
}
