package net.officefloor.hq.app.claim;

/** Who adds a line to a claim, and the line's label, quantity and unit amount. */
public record ClaimLineRequest(String by, String label, String qty, String unit) {
}
