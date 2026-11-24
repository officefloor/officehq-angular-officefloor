package net.officefloor.hq.app.person;

import java.util.List;

/** The result of a bulk grade: how many people were changed, and those people as they now stand. */
public record BulkGraded(int changed, List<Person> people) {
}
