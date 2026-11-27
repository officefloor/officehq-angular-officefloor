package net.officefloor.hq.app.quick;

import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonResponse;

/** The person the claim landed on (new or existing), whether they were added, and the new claim. */
public record QuickAddResponse(PersonResponse person, boolean personAdded, ClaimResponse claim) {
}
