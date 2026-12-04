package net.officefloor.hq.app.claim;

/** The body of a claim's line: its label, quantity (a whole number) and unit amount, as typed. */
public record LineRequest(String label, String qty, String unit) {
}
