package net.officefloor.hq.app.claim;

/** A validated quick-add: the person's name (trimmed) and the claim (amount, no date, empty note). */
public record QuickClaimChange(String name, ClaimChange claim) {
}
