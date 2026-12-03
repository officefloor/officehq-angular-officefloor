package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.hq.app.person.PersonResponse;

/** How many people a grade merge moved, and those people as now stored, in list order. */
public record GradeMergeResponse(int changed, List<PersonResponse> people) {
}
