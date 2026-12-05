package net.officefloor.hq.app.claim;

/**
 * A claim just voided, whether it was SETTLED before (then its frozen figure is reversed), and the reason it was
 * voided with (null when none).
 */
public record VoidedClaim(Claim claim, boolean wasSettled, String reason) {
}
