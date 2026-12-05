package net.officefloor.hq.app.claim;

/** A claim line once read and checked: its label (trimmed), quantity (at least 1) and unit amount in cents. */
public record ValidClaimLine(String label, int qty, long unitCents) {
}
