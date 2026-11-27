package net.officefloor.hq.app.sheet;

/** A line of a claim: its label, its quantity and its unit amount with two decimals. */
public record ClaimLine(String label, int qty, String unit) {
}
