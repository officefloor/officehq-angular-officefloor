package net.officefloor.hq.app.claim;

/** Body of adding a line to a claim: its label, quantity and unit amount, as typed. */
public record ClaimLineRequest(String label, String qty, String unit) {
}
