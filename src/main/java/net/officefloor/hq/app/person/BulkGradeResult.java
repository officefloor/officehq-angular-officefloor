package net.officefloor.hq.app.person;

import java.util.List;

/** The answer to a bulk grade: how many people were changed, and those people as stored now. */
public record BulkGradeResult(int changed, List<Person> people) {
}
