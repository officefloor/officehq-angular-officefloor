package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonResponse;

/** The person the claim landed on (created when {@code created}) and the new claim. */
public record QuickAddResponse(PersonResponse person, boolean created, ClaimResponse claim) {
}
