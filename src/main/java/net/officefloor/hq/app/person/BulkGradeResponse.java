package net.officefloor.hq.app.person;

import java.util.List;

/** How many people a bulk grade changed, and those people as now stored, in list order. */
public record BulkGradeResponse(int changed, List<PersonResponse> people) {
}
