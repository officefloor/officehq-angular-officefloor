package net.officefloor.hq.app.claim;

/** Request body to change a claim's status: who is acting and the action (open, settle or void). */
public record ClaimStatusRequest(String user, String action) {
}
