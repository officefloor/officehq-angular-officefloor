package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;

/**
 * One checked line of a paste: the named person, the claim's checked fields and the DRAFT claim of theirs the line
 * updates (same date and note, as it stood before the paste; null when the line adds a claim).
 */
public record PastedClaim(Person person, ValidClaim claim, Claim draft) {
}
