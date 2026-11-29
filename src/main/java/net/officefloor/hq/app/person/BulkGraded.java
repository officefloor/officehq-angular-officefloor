package net.officefloor.hq.app.person;

import java.util.List;

/** The result of a bulk grade: how many people were changed, and those people as stored now. */
public record BulkGraded(int changed, List<PersonResponse> people) {
}
