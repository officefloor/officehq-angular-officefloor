package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;

/** The outcome of a quick-add: the person the claim is for, the claim, and whether the person was added. */
public record QuickAdded(Person person, Claim claim, boolean personAdded) {
}
