package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.hq.app.person.PersonResponse;

/** The result of a grade merge: the grades, how many people were given the other grade, and those people as stored now. */
public record GradeMerged(String from, String into, int changed, List<PersonResponse> people) {
}
