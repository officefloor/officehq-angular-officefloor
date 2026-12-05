package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;

/** One checked line of a paste: the named person and the claim's checked fields. */
public record PastedClaim(Person person, ValidClaim claim) {
}
