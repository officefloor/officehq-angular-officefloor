package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.person.PersonFields;

/** A quick-add once validated: the person (grade A if new) and the claim (date null = sheet's today). */
public record QuickAddFields(PersonFields person, ClaimFields claim) {
}
