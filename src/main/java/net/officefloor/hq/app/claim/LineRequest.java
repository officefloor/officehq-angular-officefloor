package net.officefloor.hq.app.claim;

/** Body of adding a line to a claim: the signed-in user, the line's label, quantity and unit amount. */
public record LineRequest(String user, String label, String qty, String unit) {
}
