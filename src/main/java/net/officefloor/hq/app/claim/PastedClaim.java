package net.officefloor.hq.app.claim;

/** One pasted line: the name it gives and the claim's values, checked by the claim form's rules. */
public record PastedClaim(int line, String name, ClaimInput input) {
}
