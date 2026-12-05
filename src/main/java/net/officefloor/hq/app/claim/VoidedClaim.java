package net.officefloor.hq.app.claim;

/** A claim just voided, and whether it was SETTLED before (then its frozen figure is reversed). */
public record VoidedClaim(Claim claim, boolean wasSettled) {
}
