package net.officefloor.hq.app.claim;

/** A line of a claim: its label, quantity (a whole number, at least 1) and unit amount (two decimals). */
public record ClaimLine(String label, int qty, String unit) implements java.io.Serializable {
}
