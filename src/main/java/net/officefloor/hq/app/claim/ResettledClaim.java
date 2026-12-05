package net.officefloor.hq.app.claim;

/** A claim just re-settled, with the figure it had before (null when none). */
public record ResettledClaim(Claim claim, Long oldDueCents) {
}
