package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonResponse;

/** What a quick-add made: the claim, and the person it is for (who may be new). */
public record QuickAddResponse(PersonResponse person, ClaimResponse claim) {
}
