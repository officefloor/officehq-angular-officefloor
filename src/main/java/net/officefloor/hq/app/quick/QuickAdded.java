package net.officefloor.hq.app.quick;

import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;

/** What a quick-add made: the person (new or found) and the new draft claim. */
public record QuickAdded(Person person, boolean personAdded, Claim claim) {
}
