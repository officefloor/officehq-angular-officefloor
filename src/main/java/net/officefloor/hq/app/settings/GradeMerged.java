package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.hq.app.person.Person;

/** The result of a grade merge: how many people were given the other grade, and those people as they now stand. */
public record GradeMerged(int changed, List<Person> people) {
}
