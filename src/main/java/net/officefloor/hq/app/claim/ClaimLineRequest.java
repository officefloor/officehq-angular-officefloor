package net.officefloor.hq.app.claim;

/** Request body to add a line to a claim: who is acting, the line's label, quantity and unit amount. */
public record ClaimLineRequest(String user, String label, String qty, String unit) {
}
