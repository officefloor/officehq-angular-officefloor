package net.officefloor.hq.app.person;

import java.util.List;

/** A checked bulk hold: the hold to give, and the people to hold in list order (the order they were added). */
public record ValidBulkHold(ValidHold hold, List<Person> people) {
}
