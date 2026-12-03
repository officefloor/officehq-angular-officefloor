package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;

/** A quick-add done: the person as stored now (new or found) and the claim made for them. */
public record QuickAddResult(Person person, Claim claim) {
}
