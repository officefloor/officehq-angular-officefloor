package net.officefloor.hq.app.claim;

/** The body of adding a line to a claim: the user, the label, the quantity and the unit amount. */
public record ClaimLineRequest(String user, String label, String qty, String unit) {
}
