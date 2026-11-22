package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;

/** A quick-added claim and its person; {@code personAdded} when the person was added by it. */
public record QuickClaim(Person person, boolean personAdded, Claim claim) {
}
