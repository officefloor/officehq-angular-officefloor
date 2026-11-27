package net.officefloor.hq.app.sheet;

/** The body of a claim's new line: its label, quantity and unit amount, as typed. */
public record ClaimLineRequest(String label, String qty, String unit) {
}
