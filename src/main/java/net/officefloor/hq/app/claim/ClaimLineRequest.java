package net.officefloor.hq.app.claim;

/** A line to add to a claim, as typed: its label, quantity and unit amount. */
public record ClaimLineRequest(String label, String qty, String unit) {
}
