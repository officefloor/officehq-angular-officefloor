package net.officefloor.hq.app.sheet;

/** Body of adding a line to a claim: its label, quantity and unit amount. */
public record ClaimLineRequest(String label, String qty, String unit) {
}
