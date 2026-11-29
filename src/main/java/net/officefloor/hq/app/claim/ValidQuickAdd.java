package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRequest;

/**
 * A checked quick-add: the person's values, the claim's values, the date it takes (the sheet's
 * today) and the person already on the sheet with that name (null when they are to be added).
 */
public record ValidQuickAdd(PersonRequest person, ValidClaim claim, LocalDate date, Person existing) {
}
