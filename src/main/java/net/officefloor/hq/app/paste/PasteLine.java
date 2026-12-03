package net.officefloor.hq.app.paste;

import net.officefloor.hq.app.claim.ClaimFields;

/** One pasted line once checked by the claim form's rules: the line number, the name given and the claim's fields. */
public record PasteLine(int number, String name, ClaimFields claim) {
}
