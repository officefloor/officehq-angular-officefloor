package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonResponse;

/** A quick-add as the screen sees it: the person (new or already there), the claim, and whether the person is new. */
public record QuickAddResponse(PersonResponse person, ClaimResponse claim, boolean personAdded) {
}
