package net.officefloor.hq.app.person;

import java.util.List;

/** A checked bulk retire: each person's retirement, and the people to retire in list order (the order they were added). */
public record ValidBulkRetire(ValidRetire retire, List<Person> people) {
}
